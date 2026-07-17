using DocuMaint.Application.Models;

namespace DocuMaint.Application.Interfaces;

public interface IVectorStoreService
{
    Task UpsertarAsync(VectorMetadata metadata, float[] embedding, string textoChunk, CancellationToken ct = default);
    Task UpsertarLoteAsync(VectorMetadata metadata, List<float[]> embeddings, List<TextChunk> chunks, CancellationToken ct = default);
    Task EliminarPorNamespaceAsync(string vectorNamespaceId, CancellationToken ct = default);
    Task ActualizarEstadoAsync(string vectorNamespaceId, string nuevoEstado, CancellationToken ct = default);
    Task<List<RetrievedChunk>> BuscarAsync(float[] queryEmbedding, RagQueryFilter filter, int topK = 5, CancellationToken ct = default);
}
