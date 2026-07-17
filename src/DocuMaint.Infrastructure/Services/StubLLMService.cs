using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.Services;

public class StubLLMService : ILLMService
{
    private readonly ILogger<StubLLMService> _logger;

    public StubLLMService(ILogger<StubLLMService> logger)
    {
        _logger = logger;
    }

    public Task<ChatResponse> GenerateAnswerAsync(
        string systemPrompt, string userQuestion, List<RetrievedChunk> contextChunks,
        List<MensajeHistorial>? historial = null, CancellationToken ct = default)
    {
        _logger.LogInformation("LLM Stub: pregunta con {Chunks} fragmentos de contexto", contextChunks.Count);
        return Task.FromResult(new ChatResponse
        {
            AnswerText = $"[Stub LLM] Respuesta simulada para: {userQuestion} (con {contextChunks.Count} fragmentos)"
        });
    }
}
