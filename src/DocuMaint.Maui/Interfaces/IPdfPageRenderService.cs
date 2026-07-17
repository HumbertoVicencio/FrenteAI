namespace DocuMaint.Maui.Interfaces;

public interface IPdfPageRenderService
{
    Task<List<byte[]>?> RenderPagesAsync(string filePath, CancellationToken ct = default);
}
