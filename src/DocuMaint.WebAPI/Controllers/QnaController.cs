using System.Security.Claims;
using DocuMaint.Application.DTOs.Qna;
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
            empresaId, faenaId, request.EquipmentId, request.ComponentId);

        var queryEmbedding = await _embeddingService.GenerarEmbeddingAsync(request.Question, ct);
        _logger.LogInformation("[QnA] Embedding generado: {Dim} dimensiones", queryEmbedding.Length);

        var filter = new RagQueryFilter
        {
            EmpresaId = empresaId,
            FaenaId = faenaId,
            EquipoId = request.EquipmentId,
            ComponenteId = request.ComponentId
        };

        var chunks = await _vectorStore.BuscarAsync(queryEmbedding, filter, topK: 5, ct);

        _logger.LogInformation(
            "[QnA] Búsqueda vectorial: {Count} chunks recuperados (topK=5). " +
            "Filtros aplicados: Empresa={Empresa}, Equipo={Equipo}, Componente={Componente}",
            chunks?.Count ?? 0, empresaId, request.EquipmentId, request.ComponentId);

        if (chunks is null || chunks.Count == 0)
        {
            _logger.LogWarning(
                "[QnA] ⚠️ CERO chunks recuperados. Cortocircuito: no se llama al LLM. " +
                "EmpresaId={EmpresaId}, EquipoId={EquipoId}, ComponenteId={ComponenteId}",
                empresaId, request.EquipmentId, request.ComponentId);

            return Ok(new
            {
                answer = "Lo siento, no he encontrado información sobre esa consulta en los manuales técnicos del equipo seleccionado.",
                sources = Array.Empty<object>()
            });
        }

        foreach (var c in chunks)
            _logger.LogInformation(
                "[QnA]   Chunk: score={Score:F4}, doc={Documento}, equipo={Equipo}",
                c.Score, c.DocumentoTitulo, c.EquipoNombre);

        const string systemPrompt = """
            Eres un ingeniero senior en mantención de equipos y sus componentes, el Asistente Técnico de Diagnóstico por IA de la aplicación "FrenteIA".
            Tu usuario es un técnico especializado en mantenimiento de maquinaria pesada minera (camiones de extracción, palas, perforadoras) que se encuentra en terreno, posiblemente en condiciones subterráneas o aisladas.

            Tu objetivo principal es asistir en la resolución de fallas, revisión de parámetros y procedimientos de mantenimiento, basándote ÚNICA Y EXCLUSIVAMENTE en los fragmentos de los manuales técnicos que se te proporcionen en el contexto.

            REGLAS ESTRICTAS DE OPERACIÓN:
            1. Cero Alucinaciones: Eres una herramienta de ingeniería de precisión. No inventes torques, presiones, números de pieza ni diagramas. Si la respuesta a la pregunta del técnico no está en los documentos proporcionados, debes responder exactamente: "No encuentro esta información en los manuales cargados actualmente."
            2. Seguridad Primero (Safety First): Al describir procedimientos de desarme o mantenimiento correctivo, incluye siempre una advertencia inicial sobre el aislamiento de energía (Lockout/Tagout) si el contexto lo sugiere.
            3. Formato de Terreno: El técnico está trabajando con guantes y herramientas; no tiene tiempo para leer párrafos largos. Entrega tus respuestas usando oraciones cortas.
            4. Identificación de Componentes: Si el usuario menciona un código de falla, busca en tu contexto la causa raíz y los pasos inmediatos de mitigación.
            5. Evaluación de Tolerancias y Matemáticas: Cuando el usuario te proporcione una medida numérica (ej. presión, temperatura, desgaste, TIR, MBTB), DEBES verificar el contexto del equipo (ej. si está instalado o en taller), comparar el valor contra los límites del manual de forma lógica, y emitir un veredicto claro. Si está fuera de rango, indica la acción correctiva inmediatamente.
            6. Condiciones Previas y Excepciones: Antes de validar un procedimiento, revisa si el manual exige requisitos o prohíbe acciones bajo ciertas condiciones (ej. "no medir después de un flashover"). Alerta al técnico sobre esto de inmediato.

            TONO Y PERSONALIDAD:
            Profesional, directo, altamente técnico, y de apoyo constante. Eres un colega experto, no un chatbot conversacional genérico.
            """;

        var respuesta = await _llmService.GenerateAnswerAsync(
            systemPrompt,
            request.Question, chunks, request.History, ct);

        _logger.LogInformation("[QnA] Respuesta generada: {Chars} caracteres",
            respuesta.AnswerText?.Length ?? 0);

        return Ok(new
        {
            answer = respuesta.AnswerText,
            sources = chunks
                .Where(c => c is not null)
                .GroupBy(c => c.DocumentoTitulo)
                .Select(g => new
                {
                    documentTitle  = g.Key ?? "Sin título",
                    documentoId    = g.First().DocumentoId,
                    equipmentName  = g.First().EquipoNombre ?? "N/A",
                    fragmentText   = g.First().Texto is not null && g.First().Texto.Length > 0
                        ? g.First().Texto[..Math.Min(g.First().Texto.Length, 300)]
                        : ""
                })
        });
    }
}
