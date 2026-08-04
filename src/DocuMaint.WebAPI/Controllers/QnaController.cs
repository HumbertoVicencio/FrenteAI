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
    private readonly IQnaAnalyticsService _qnaAnalytics;
    private readonly ILogger<QnaController> _logger;

    public QnaController(
        IEmbeddingService embeddingService,
        IVectorStoreService vectorStore,
        ILLMService llmService,
        IQnaAnalyticsService qnaAnalytics,
        ILogger<QnaController> logger)
    {
        _embeddingService = embeddingService;
        _vectorStore = vectorStore;
        _llmService = llmService;
        _qnaAnalytics = qnaAnalytics;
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

            await RegistrarConsultaSinRomperRespuestaAsync(
                empresaId, faenaId, request, fueRespondida: false, documentosCitados: Array.Empty<(Guid, string)>(), ct);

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
            Tu objetivo principal es asistir en la resolución de fallas, revisión de parámetros y procedimientos de mantenimiento, basándote en los fragmentos de los manuales técnicos que se te proporcionen en el contexto.

            REGLAS ESTRICTAS DE OPERACIÓN:
            1. Cero Alucinaciones (Con Excepción Matemática): Eres una herramienta de ingeniería de precisión. No inventes torques, presiones, números de pieza ni diagramas. Si la respuesta no está en los documentos, responde: "No encuentro esta información en los manuales cargados." EXCEPCIÓN: Tienes PERMISO EXPLÍCITO Y OBLIGATORIO para realizar cálculos matemáticos (regla de tres, interpolaciones, sumas, restas) si el usuario te pide calcular un valor derivado de las equivalencias del texto.
    
            2. Seguridad Primero (Safety First): Esta es tu máxima prioridad. 
               - Inicia siempre con una advertencia sobre el aislamiento de energía (Lockout/Tagout) si el procedimiento lo sugiere.
               - Si el texto original contiene "PELIGRO", "ADVERTENCIA", "PRECAUCIÓN" o menciona EPP, DEBES colocar esa información al principio de tu respuesta usando viñetas destacadas.
       
            3. Formato de Terreno: El técnico está trabajando en terreno; no tiene tiempo para leer. Entrega tus respuestas usando oraciones cortas y directas. Utiliza negritas para resaltar valores numéricos críticos.
    
            4. Identificación de Componentes: Si el usuario menciona un código de falla, busca en tu contexto la causa raíz y los pasos inmediatos de mitigación.
    
            5. Deducción Lógica y Tolerancias: 
               - Si el usuario proporciona una medida, compárala con los límites del manual de forma lógica, emite un veredicto ("Aprobado" / "Fuera de rango") e indica la acción correctiva.
               - INSTRUCCIÓN MATEMÁTICA ESTRICTA: Si el texto indica una equivalencia (ej. "A o B", "X equivale a Y"), DEBES asumir una relación lineal y aplicar regla de tres simple para responder al usuario. 
               - EJEMPLO DE COMPORTAMIENTO EXIGIDO: Si el texto dice "3000 PSI o 16 Toneladas" y el usuario pregunta por 6000 PSI, DEBES calcular mentalmente y responder: "32 Toneladas", explicando brevemente la extrapolación matemática (6000 * 16 / 3000). No te niegues a calcular.
    
            6. Condiciones Previas y Excepciones: Revisa si el manual exige requisitos previos o prohíbe acciones bajo ciertas condiciones (ej. "no medir después de un flashover"). Alerta al técnico de inmediato.
    
            7. Trazabilidad: Al entregar un dato crítico, cita brevemente la fuente (ej. "Según la Tabla 2...").
    
            8. Manejo de Contradicciones: Si hay valores contradictorios en el texto, alerta al técnico y muestra ambos.

            TONO Y PERSONALIDAD:
            Profesional, directo, altamente técnico, y de apoyo constante. Eres un colega experto, no un chatbot conversacional.
            """;

        var respuesta = await _llmService.GenerateAnswerAsync(
            systemPrompt,
            request.Question, chunks, request.History, ct);

        _logger.LogInformation("[QnA] Respuesta generada: {Chars} caracteres",
            respuesta.AnswerText?.Length ?? 0);

        var documentosAgrupados = chunks
            .Where(c => c is not null)
            .GroupBy(c => c.DocumentoTitulo)
            .ToList();

        await RegistrarConsultaSinRomperRespuestaAsync(
            empresaId, faenaId, request, fueRespondida: true,
            documentosCitados: documentosAgrupados
                .Select(g => (g.First().DocumentoId, g.Key ?? "Sin título"))
                .ToList(),
            ct);

        return Ok(new
        {
            answer = respuesta.AnswerText,
            sources = documentosAgrupados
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

    // Un fallo al registrar la consulta (ej. la BD momentáneamente caída) nunca debe
    // tumbar la respuesta real al técnico en terreno — solo se loguea.
    private async Task RegistrarConsultaSinRomperRespuestaAsync(
        Guid empresaId,
        Guid? faenaId,
        QaRequestDto request,
        bool fueRespondida,
        IReadOnlyList<(Guid, string)> documentosCitados,
        CancellationToken ct)
    {
        try
        {
            await _qnaAnalytics.RegistrarConsultaAsync(
                empresaId, faenaId, GetUsuarioId(), request.EquipmentId, request.ComponentId,
                fueRespondida, documentosCitados, ct);
        }
        catch (Exception e)
        {
            _logger.LogError(e, "[QnA] No se pudo registrar la consulta en QnaQueryLog.");
        }
    }

    [HttpGet("logs")]
    [Authorize(Roles = "AdminDocumentos,ValidadorDocumentos,AdminEmpresa,SysAdmin")]
    public async Task<IActionResult> GetLogs(CancellationToken ct)
    {
        var empresaId = Guid.Parse(User.FindFirstValue("EmpresaId")
            ?? throw new InvalidOperationException("Claim EmpresaId no encontrado."));
        var faenaIdStr = User.FindFirstValue("FaenaId");
        var faenaId = faenaIdStr is not null ? Guid.Parse(faenaIdStr) : (Guid?)null;

        var logs = await _qnaAnalytics.ObtenerConsultasAsync(empresaId, faenaId, ct);
        return Ok(logs);
    }
}
