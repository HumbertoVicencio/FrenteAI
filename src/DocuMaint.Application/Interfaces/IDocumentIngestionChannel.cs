namespace DocuMaint.Application.Interfaces;

public interface IDocumentIngestionChannel
{
    ValueTask WriteAsync(Guid documentoId, CancellationToken ct = default);
    IAsyncEnumerable<Guid> ReadAllAsync(CancellationToken ct = default);
}
