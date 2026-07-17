using System.Threading.Channels;
using DocuMaint.Application.Interfaces;

namespace DocuMaint.Application.Services;

public class DocumentIngestionChannel : IDocumentIngestionChannel
{
    private readonly Channel<Guid> _channel;

    public DocumentIngestionChannel(int capacidad = 256)
    {
        var options = new BoundedChannelOptions(capacidad)
        {
            FullMode = BoundedChannelFullMode.Wait
        };
        _channel = Channel.CreateBounded<Guid>(options);
    }

    public ValueTask WriteAsync(Guid documentoId, CancellationToken ct = default)
    {
        return _channel.Writer.WriteAsync(documentoId, ct);
    }

    public IAsyncEnumerable<Guid> ReadAllAsync(CancellationToken ct = default)
    {
        return _channel.Reader.ReadAllAsync(ct);
    }
}
