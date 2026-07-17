using System.Collections.Concurrent;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Maui.Services;

public class TempFileManager : IDisposable
{
    private readonly ILogger<TempFileManager> _logger;
    private readonly ConcurrentDictionary<string, Timer> _timers = new();

    public TempFileManager(ILogger<TempFileManager> logger)
    {
        _logger = logger;
        LimpiarArchivosHuerfanos();
    }

    public string RegistrarTempFile(string rutaEncriptada)
    {
        var tempPath = Path.Combine(FileSystem.CacheDirectory, $"pdf_{Guid.NewGuid():N}.pdf");
        return tempPath;
    }

    public void ProgramarLimpieza(string tempPath, TimeSpan delay)
    {
        var timer = new Timer(_ => EjecutarLimpieza(tempPath), null, delay, Timeout.InfiniteTimeSpan);

        _timers.AddOrUpdate(tempPath,
            _ => timer,
            (_, viejo) =>
            {
                viejo.Dispose();
                return timer;
            });

        _logger.LogDebug("Limpieza programada para {Archivo} en {Minutos}min",
            Path.GetFileName(tempPath), delay.TotalMinutes);
    }

    public void LimpiarAhora(string tempPath)
    {
        if (_timers.TryRemove(tempPath, out var timer))
        {
            timer.Dispose();
        }

        EjecutarLimpieza(tempPath);
    }

    public void LimpiarTodos()
    {
        foreach (var (ruta, timer) in _timers)
        {
            timer.Dispose();
            EjecutarLimpieza(ruta);
        }
        var count = _timers.Count;
        _timers.Clear();

        _logger.LogInformation("Limpieza masiva de {Count} archivos temporales completada", count);
    }

    private void EjecutarLimpieza(string ruta)
    {
        try
        {
            if (File.Exists(ruta))
            {
                File.Delete(ruta);
                _logger.LogDebug("Archivo temporal eliminado: {Archivo}", Path.GetFileName(ruta));
            }
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "No se pudo eliminar archivo temporal: {Archivo}", ruta);
        }
    }

    private void LimpiarArchivosHuerfanos()
    {
        try
        {
            var cacheDir = FileSystem.CacheDirectory;
            if (!Directory.Exists(cacheDir))
                return;

            var huerfanos = Directory.GetFiles(cacheDir, "pdf_*.pdf");
            foreach (var archivo in huerfanos)
            {
                try { File.Delete(archivo); }
                catch { /* ignore */ }
            }

            if (huerfanos.Length > 0)
                _logger.LogInformation("Limpiados {Count} archivos huérfanos del cache", huerfanos.Length);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex, "Error limpiando archivos huérfanos");
        }
    }

    public void Dispose()
    {
        foreach (var (_, timer) in _timers)
            timer.Dispose();
        _timers.Clear();
    }
}
