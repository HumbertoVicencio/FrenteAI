using System.Threading.Channels;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Options;
using Microsoft.Extensions.Options;

namespace DocuMaint.Application.Services;

public class DocumentIngestionChannel : IDocumentIngestionChannel
{
    private readonly Channel<Guid> _channel;

    public DocumentIngestionChannel(IOptions<IngestionChannelOptions> options)
    {
        var channelOptions = new BoundedChannelOptions(options.Value.Capacity)
        {
            FullMode = BoundedChannelFullMode.Wait
        };
        _channel = Channel.CreateBounded<Guid>(channelOptions);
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
