using DocuMaint.Application.Models;

namespace DocuMaint.Application.Interfaces;

public interface ILLMService
{
    Task<ChatResponse> GenerateAnswerAsync(
        string systemPrompt,
        string userQuestion,
        List<RetrievedChunk> contextChunks,
        List<MensajeHistorial>? historial = null,
        CancellationToken ct = default);
}
