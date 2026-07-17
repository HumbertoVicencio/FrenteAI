namespace DocuMaint.Application.Interfaces;

public interface IEmbeddingService
{
    Task<float[]> GenerarEmbeddingAsync(string texto, CancellationToken ct = default);
    Task<List<float[]>> GenerarEmbeddingsAsync(List<string> textos, CancellationToken ct = default);
}
