namespace DocuMaint.Application.Interfaces;

public interface IPdfStorageService
{
    Task<string> SaveAsync(string nombreArchivo, Stream contenido, CancellationToken ct = default);
    Task<Stream> GetAsync(string ruta, CancellationToken ct = default);
    Task DeleteAsync(string ruta, CancellationToken ct = default);
}
