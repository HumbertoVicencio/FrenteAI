using DocuMaint.Application.Interfaces;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.Services;

public class LocalPdfStorageService : IPdfStorageService
{
    private readonly string _basePath;
    private readonly ILogger<LocalPdfStorageService> _logger;

    public LocalPdfStorageService(ILogger<LocalPdfStorageService> logger)
    {
        _logger = logger;
        _basePath = Path.Combine(Directory.GetCurrentDirectory(), "uploads");
        Directory.CreateDirectory(_basePath);
    }

    public async Task<string> SaveAsync(string nombreArchivo, Stream contenido, CancellationToken ct = default)
    {
        var fileName = $"{Guid.NewGuid():N}_{nombreArchivo}";
        var filePath = Path.Combine(_basePath, fileName);

        await using var fileStream = File.Create(filePath);
        await contenido.CopyToAsync(fileStream, ct);

        _logger.LogInformation("PDF guardado: {Path}", filePath);
        return filePath;
    }

    public async Task<Stream> GetAsync(string ruta, CancellationToken ct = default)
    {
        if (!File.Exists(ruta))
            throw new FileNotFoundException($"Archivo no encontrado: {ruta}");

        var memoryStream = new MemoryStream();
        await using var fileStream = File.OpenRead(ruta);
        await fileStream.CopyToAsync(memoryStream, ct);
        memoryStream.Position = 0;

        return memoryStream;
    }

    public Task DeleteAsync(string ruta, CancellationToken ct = default)
    {
        if (File.Exists(ruta))
        {
            File.Delete(ruta);
            _logger.LogInformation("PDF eliminado: {Path}", ruta);
        }

        return Task.CompletedTask;
    }
}
