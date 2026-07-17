using DocuMaint.Application.Interfaces;
using Microsoft.Extensions.Logging;
using Microsoft.Extensions.Options;
using OpenAI;
using OpenAI.Embeddings;

namespace DocuMaint.Infrastructure.Services;

public class OpenAIEmbeddingService : IEmbeddingService
{
    private readonly OpenAIClient _client;
    private readonly string _model;
    private readonly ILogger<OpenAIEmbeddingService> _logger;

    public OpenAIEmbeddingService(
        OpenAIClient client,
        IOptions<EmbeddingOptions> options,
        ILogger<OpenAIEmbeddingService> logger)
    {
        _client = client;
        _model = options.Value.Model;
        _logger = logger;
    }

    public async Task<float[]> GenerarEmbeddingAsync(string texto, CancellationToken ct = default)
    {
        var result = await _client.GetEmbeddingClient(_model)
            .GenerateEmbeddingAsync(texto, cancellationToken: ct);
        return result.Value.ToFloats().ToArray();
    }

    public async Task<List<float[]>> GenerarEmbeddingsAsync(List<string> textos, CancellationToken ct = default)
    {
        var resultados = new List<float[]>(textos.Count);
        foreach (var lote in textos.Chunk(20))
        {
            var tareas = lote.Select(t => GenerarEmbeddingAsync(t, ct));
            var embeddingsLote = await Task.WhenAll(tareas);
            resultados.AddRange(embeddingsLote);
        }
        _logger.LogInformation("Generados {Count} embeddings en lotes de 20", resultados.Count);
        return resultados;
    }
}
