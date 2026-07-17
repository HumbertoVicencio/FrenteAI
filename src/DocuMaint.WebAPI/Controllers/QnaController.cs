using System.Security.Claims;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;
using Microsoft.Extensions.Logging;

namespace DocuMaint.WebAPI.Controllers;

[ApiController]
[Route("api/qna")]
public class QnaController : BaseController
{
    private readonly IEmbeddingService _embeddingService;
    private readonly IVectorStoreService _vectorStore;
    private readonly ILLMService _llmService;
    private readonly ILogger<QnaController> _logger;

    public QnaController(
        IEmbeddingService embeddingService,
        IVectorStoreService vectorStore,
        ILLMService llmService,
        ILogger<QnaController> logger)
    {
        _embeddingService = embeddingService;
        _vectorStore = vectorStore;
        _llmService = llmService;
        _logger = logger;
    }

    [HttpPost("ask")]
    [Authorize]
    public async Task<IActionResult> Ask([FromBody] QaRequestDto request, CancellationToken ct)
    {
        var empresaId = Guid.Parse(User.FindFirstValue("EmpresaId")
            ?? throw new InvalidOperationException("Claim EmpresaId no encontrado."));
        var faenaIdStr = User.FindFirstValue("FaenaId");
        var faenaId = faenaIdStr is not null ? Guid.Parse(faenaIdStr) : (Guid?)null;

        _logger.LogInformation(
            "[QnA] Pregunta recibida. Empresa={EmpresaId}, Faena={FaenaId}, Equipo={EquipoId}, Componente={ComponenteId}",
            empresaId, faenaId, request.EquipoId, request.ComponenteId);

        var queryEmbedding = await _embeddingService.GenerarEmbeddingAsync(request.Pregunta, ct);
        _logger.LogInformation("[QnA] Embedding generado: {Dim} dimensiones", queryEmbedding.Length);

        var filter = new RagQueryFilter
        {
            EmpresaId = empresaId,
            FaenaId = faenaId,
            EquipoId = request.EquipoId,
            ComponenteId = request.ComponenteId
        };

        var chunks = await _vectorStore.BuscarAsync(queryEmbedding, filter, topK: 5, ct);

        _logger.LogInformation(
            "[QnA] Búsqueda vectorial: {Count} chunks recuperados (topK=5). " +
            "Filtros aplicados: Empresa={Empresa}, Equipo={Equipo}, Componente={Componente}",
            chunks?.Count ?? 0, empresaId, request.EquipoId, request.ComponenteId);

        if (chunks is null || chunks.Count == 0)
        {
            _logger.LogWarning(
                "[QnA] ⚠️ CERO chunks recuperados. Cortocircuito: no se llama al LLM. " +
                "EmpresaId={EmpresaId}, EquipoId={EquipoId}, ComponenteId={ComponenteId}",
                empresaId, request.EquipoId, request.ComponenteId);

            return Ok(new
            {
                respuesta = "Lo siento, no he encontrado información sobre esa consulta en los manuales técnicos del equipo seleccionado.",
                fuentes = Array.Empty<object>()
            });
        }

        foreach (var c in chunks)
            _logger.LogInformation(
                "[QnA]   Chunk: score={Score:F4}, doc={Documento}, equipo={Equipo}",
                c.Score, c.DocumentoTitulo, c.EquipoNombre);

        var respuesta = await _llmService.GenerateAnswerAsync(
            "Eres un asistente técnico experto en mantenimiento industrial...",
            request.Pregunta, chunks, request.Historial, ct);

        _logger.LogInformation("[QnA] Respuesta generada: {Chars} caracteres",
            respuesta.AnswerText?.Length ?? 0);

        return Ok(new
        {
            respuesta = respuesta.AnswerText,
            fuentes = chunks
                .Where(c => c is not null)
                .GroupBy(c => c.DocumentoTitulo)
                .Select(g => new
                {
                    documentoTitulo = g.Key ?? "Sin título",
                    equipoNombre = g.First().EquipoNombre ?? "N/A",
                    textoFragmento = g.First().Texto is not null && g.First().Texto.Length > 0
                        ? g.First().Texto[..Math.Min(g.First().Texto.Length, 300)]
                        : ""
                })
        });
    }
}

public class QaRequestDto
{
    public string Pregunta { get; set; } = null!;
    public Guid? EquipoId { get; set; }
    public Guid? ComponenteId { get; set; }
    public List<MensajeHistorial>? Historial { get; set; }
}
