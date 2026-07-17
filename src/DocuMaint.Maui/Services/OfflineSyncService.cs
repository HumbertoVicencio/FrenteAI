using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using DocuMaint.Maui.Data;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Interfaces;
using DocuMaint.Maui.Models;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging;
using Polly;
using Polly.Retry;

namespace DocuMaint.Maui.Services;

public class OfflineSyncService
{
    private readonly HttpClient _httpClient;
    private readonly IAuthTokenProvider _authToken;
    private readonly SecureFileStorageService _fileStorage;
    private readonly DatabaseKeyService _keyService;
    private readonly ILogger<OfflineSyncService> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new() { PropertyNameCaseInsensitive = true };

    private static readonly ResiliencePipeline RetryPipeline = new ResiliencePipelineBuilder()
        .AddRetry(new RetryStrategyOptions
        {
            MaxRetryAttempts = 3, BackoffType = DelayBackoffType.Exponential,
            Delay = TimeSpan.FromSeconds(2), MaxDelay = TimeSpan.FromSeconds(8),
            ShouldHandle = args => args.Outcome.Exception switch
            {
                HttpRequestException => PredicateResult.True(),
                IOException => PredicateResult.True(),
                TaskCanceledException tce when tce.InnerException is IOException or HttpRequestException => PredicateResult.True(),
                _ => PredicateResult.False()
            },
            OnRetry = args =>
            {
                if (args.Context.Properties.TryGetValue(LoggerKey, out var logObj) && logObj is ILogger log)
                    log.LogWarning("Reintento {A}/4 PDF tras {D}ms", args.AttemptNumber + 1, args.RetryDelay.TotalMilliseconds);
                return ValueTask.CompletedTask;
            }
        }).Build();

    private static readonly ResiliencePropertyKey<ILogger?> LoggerKey = new("Logger");

    public OfflineSyncService(HttpClient httpClient, IAuthTokenProvider authToken,
        SecureFileStorageService fileStorage, DatabaseKeyService keyService, ILogger<OfflineSyncService> logger)
    { _httpClient = httpClient; _authToken = authToken; _fileStorage = fileStorage; _keyService = keyService; _logger = logger; }

    public Task SincronizarMetadatosAsync(CancellationToken ct = default)
        => SincronizarInternoAsync(false, null, ct);

    public Task SincronizarAsync(bool forzar = false, IProgress<SyncProgressInfo>? progress = null, CancellationToken ct = default)
    {
        var enWifi = Connectivity.Current.ConnectionProfiles.Contains(ConnectionProfile.WiFi);
        return SincronizarInternoAsync(enWifi || forzar, progress, ct);
    }

    private async Task SincronizarInternoAsync(bool descargar, IProgress<SyncProgressInfo>? progress, CancellationToken ct)
    {
        Reportar(progress, SyncFase.Conectando, "Conectando...");
        _logger.LogWarning(">>> TRACE A: Iniciando HTTP GET a sincronizar...");
        var token = await _authToken.GetTokenAsync();
        _httpClient.DefaultRequestHeaders.Authorization = new AuthenticationHeaderValue("Bearer", token);

        var desdeStr = Preferences.Default.Get("UltimaSincronizacion", "");
        if (string.IsNullOrEmpty(desdeStr))
            desdeStr = "2000-01-01T00:00:00Z";

        var url = $"/api/documentos/sincronizar?desde={Uri.EscapeDataString(desdeStr)}";
        _logger.LogWarning(">>> TRACE A2: URL sync: {Url}", url);

        var resp = await _httpClient.GetAsync(url, ct);
        _logger.LogWarning(">>> TRACE A3: HTTP Status: {Status}", resp.StatusCode);

        var bodyRaw = await resp.Content.ReadAsStringAsync(ct);
        _logger.LogWarning(">>> TRACE A4: Response body (primeros 500 chars): {Body}", bodyRaw.Length > 500 ? bodyRaw[..500] : bodyRaw);

        resp.EnsureSuccessStatusCode();

        List<SyncDocumentDto> remotos;
        try
        {
            remotos = JsonSerializer.Deserialize<List<SyncDocumentDto>>(bodyRaw, JsonOptions) ?? new();
        }
        catch (JsonException jex)
        {
            _logger.LogError(jex, "Error deserializando respuesta del API. Body: {Body}", bodyRaw[..Math.Min(500, bodyRaw.Length)]);
            remotos = new();
        }

        _logger.LogWarning(">>> TRACE B: HTTP OK. Documentos recibidos del backend: {Count}", remotos.Count);
        _logger.LogInformation("API devolvió {Count} documentos. descargarPDFs={Descargar}", remotos.Count, descargar);

        if (remotos.Count == 0) { Reportar(progress, SyncFase.Completado, "Todo actualizado."); return; }

        await using var db = new AppDbContextLocal(_keyService);

        // 1. Tablas maestras (FKs deben existir antes de insertar documentos)
        await UpsertCategoriasAsync(db, remotos, ct);
        await UpsertEquiposAsync(db, remotos, ct);
        if (!await GuardarTaxonomiaAsync(db, progress, ct)) return;
        await UpsertComponentesAsync(db, remotos, ct);
        if (!await GuardarTaxonomiaAsync(db, progress, ct)) return;

        // 2. Limpiar obsoletos
        await EliminarObsoletosAsync(db, remotos, ct);
        await db.SaveChangesAsync(ct);

        // 3. Documentos (metadatos o PDFs) — guardan dentro de cada método
        if (descargar)
            await DescargarDocumentosAsync(db, remotos, progress, ct);
        else
            await MarcarPendientesAsync(db, remotos, ct);

        // 4. Guardar relaciones join
        try { await db.SaveChangesAsync(ct); }
        catch (DbUpdateException ex)
        {
            _logger.LogError(ex, "FK error. Inner: {Inner}", ex.InnerException?.Message);
            Reportar(progress, SyncFase.Error, $"Error BD: {ex.InnerException?.Message ?? ex.Message}");
            return;
        }

        Preferences.Default.Set("UltimaSincronizacion", DateTime.UtcNow.ToString("yyyy-MM-ddTHH:mm:ssZ"));
        Reportar(progress, SyncFase.Completado, descargar ? "Sincronización completa." : "Metadatos OK.");
    }

    private async Task<bool> GuardarTaxonomiaAsync(AppDbContextLocal db, IProgress<SyncProgressInfo>? progress, CancellationToken ct)
    {
        try { await db.SaveChangesAsync(ct); return true; }
        catch (DbUpdateException ex)
        {
            _logger.LogError(ex, "Taxonomia FK error. Inner: {Inner}", ex.InnerException?.Message);
            Reportar(progress, SyncFase.Error, $"Error guardando taxonomía: {ex.InnerException?.Message ?? ex.Message}");
            return false;
        }
    }

    // ═══════════════ TAXONOMÍA (solo IDs, sin navegación) ═════════════

    private async Task UpsertCategoriasAsync(AppDbContextLocal db, List<SyncDocumentDto> docs, CancellationToken ct)
    {
        foreach (var item in docs.GroupBy(d => d.CategoriaId).Select(g => g.First()))
        {
            if (!await db.Categorias.AnyAsync(c => c.Id == item.CategoriaId, ct))
                db.Categorias.Add(new CategoriaLocal { Id = item.CategoriaId, Nombre = item.CategoriaNombre });
        }
    }

    private async Task UpsertEquiposAsync(AppDbContextLocal db, List<SyncDocumentDto> docs, CancellationToken ct)
    {
        foreach (var item in docs.GroupBy(d => d.EquipoId).Select(g => g.First()))
        {
            var existente = await db.Equipos.FirstOrDefaultAsync(e => e.Codigo == item.EquipoCodigo, ct);
            if (existente is null)
                db.Equipos.Add(new EquipoLocal { Id = item.EquipoId, Codigo = item.EquipoCodigo, Nombre = item.EquipoNombre });
            else
            {
                existente.Id = item.EquipoId;
                existente.Nombre = item.EquipoNombre;
            }
        }
    }

    private async Task UpsertComponentesAsync(AppDbContextLocal db, List<SyncDocumentDto> docs, CancellationToken ct)
    {
        foreach (var item in docs.SelectMany(d => d.Componentes).GroupBy(c => c.Id).Select(g => g.First()))
        {
            var existente = await db.Componentes.FindAsync(new object[] { item.Id }, ct);
            if (existente is null)
            {
                var eqCodigo = docs.First(d => d.Componentes.Any(c => c.Id == item.Id)).EquipoCodigo;
                var eq = await db.Equipos.FirstOrDefaultAsync(e => e.Codigo == eqCodigo, ct);
                db.Componentes.Add(new ComponenteLocal
                {
                    Id = item.Id, Codigo = item.Codigo, Nombre = item.Nombre,
                    EquipoId = eq?.Id ?? Guid.Empty
                });
            }
            else
            {
                existente.Codigo = item.Codigo;
                existente.Nombre = item.Nombre;
            }
        }
    }

    // ═══════════════ LIMPIEZA ══════════════════════════════════════════

    private async Task EliminarObsoletosAsync(AppDbContextLocal db, List<SyncDocumentDto> remotos, CancellationToken ct)
    {
        var ids = remotos.Select(d => d.DocumentoId).ToHashSet();
        var obsoletos = await db.Documentos.Where(d => !ids.Contains(d.Id)).ToListAsync(ct);
        foreach (var obs in obsoletos)
        {
            if (File.Exists(obs.RutaLocalEncriptada)) await _fileStorage.DeleteAsync(obs.RutaLocalEncriptada);
            db.Documentos.Remove(obs);
        }
    }

    // ═══════════════ MARCAR PENDIENTES ═════════════════════════════════

    private async Task MarcarPendientesAsync(AppDbContextLocal db, List<SyncDocumentDto> remotos, CancellationToken ct)
    {
        _logger.LogWarning("MarcarPendientes: {Count} documentos remotos", remotos.Count);
        foreach (var remoto in remotos)
        {
            try
            {
            _logger.LogWarning(">>> TRACE C: Intentando guardar en SQLite el doc ID: {Id} [{Titulo}]", remoto.DocumentoId, remoto.Titulo);
            var local = await db.Documentos.FindAsync(new object[] { remoto.DocumentoId }, ct);

            if (local is not null && local.VersionId == remoto.VersionId)
            {
                _logger.LogDebug("Doc {Id} ya actualizado v{Ver}", remoto.DocumentoId, remoto.NumeroVersion);
                continue;
            }

            var catId = (await db.Categorias.FirstOrDefaultAsync(c => c.Nombre == remoto.CategoriaNombre, ct))?.Id ?? Guid.Empty;
            var eqId = (await db.Equipos.FirstOrDefaultAsync(e => e.Codigo == remoto.EquipoCodigo, ct))?.Id ?? Guid.Empty;

            _logger.LogInformation("Upsert doc {Id}: {Titulo} cat={CatId} eq={EqId}", remoto.DocumentoId, remoto.Titulo, catId, eqId);

            if (local is null)
            {
                local = new DocumentoLocal
                {
                    Id = remoto.DocumentoId, VersionId = remoto.VersionId,
                    CategoriaId = catId, EquipoId = eqId,
                    Titulo = remoto.Titulo, NombreArchivo = remoto.NombreArchivo,
                    TamanoBytes = remoto.TamanoBytes, NumeroVersion = remoto.NumeroVersion,
                    RutaLocalEncriptada = "", PendienteDescarga = true,
                    FechaAprobacion = remoto.FechaAprobacion, FechaSincronizacion = DateTime.UtcNow
                };
                db.Documentos.Add(local);
                _logger.LogInformation("Documento NUEVO agregado: {Id}", remoto.DocumentoId);
            }
            else
            {
                local.VersionId = remoto.VersionId;
                local.NumeroVersion = remoto.NumeroVersion;
                local.PendienteDescarga = true;
                local.FechaSincronizacion = DateTime.UtcNow;
                _logger.LogInformation("Documento ACTUALIZADO: {Id}", remoto.DocumentoId);
            }

            await db.SaveChangesAsync(ct);
            _logger.LogInformation("SaveChanges OK para doc {Id}", remoto.DocumentoId);

            // Join table
            var idsActuales = await db.DocumentosComponentes
                .Where(dc => dc.DocumentoId == remoto.DocumentoId)
                .Select(dc => dc.ComponenteId).ToListAsync(ct);
            var idsRemotos = remoto.Componentes.Select(c => c.Id).ToHashSet();

            foreach (var cid in idsRemotos.Where(id => !idsActuales.Contains(id)))
                db.DocumentosComponentes.Add(new DocumentoComponenteLocal { DocumentoId = remoto.DocumentoId, ComponenteId = cid });
            }
            catch (Exception ex)
            {
                _logger.LogWarning(">>> TRACE D: FALLO FATAL en Doc {Id}: {Error} - Inner: {Inner}",
                    remoto.DocumentoId, ex.Message, ex.InnerException?.Message);
            }
        }
    }

    // ═══════════════ DESCARGA PDFs ═════════════════════════════════════

    private async Task DescargarDocumentosAsync(AppDbContextLocal db, List<SyncDocumentDto> remotos,
        IProgress<SyncProgressInfo>? progress, CancellationToken ct)
    {
        var total = remotos.Count; var ok = 0; var fail = 0;

        foreach (var remoto in remotos)
        {
            ct.ThrowIfCancellationRequested();
            try
            {
                Reportar(progress, SyncFase.Descargando, $"Descargando: {remoto.Titulo} ({ok + 1}/{total})", total, ok, fail);

                var local = await db.Documentos.FindAsync(new object[] { remoto.DocumentoId }, ct);
                if (local is not null && local.VersionId == remoto.VersionId && !local.PendienteDescarga)
                { ok++; continue; }

                var catId = (await db.Categorias.FirstOrDefaultAsync(c => c.Nombre == remoto.CategoriaNombre, ct))?.Id ?? Guid.Empty;
                var eqId = (await db.Equipos.FirstOrDefaultAsync(e => e.Codigo == remoto.EquipoCodigo, ct))?.Id ?? Guid.Empty;

                // 1. SIEMPRE guardar metadatos (sin esperar al PDF)
                if (local is null)
                {
                    local = new DocumentoLocal
                    {
                        Id = remoto.DocumentoId, VersionId = remoto.VersionId,
                        CategoriaId = catId, EquipoId = eqId,
                        Titulo = remoto.Titulo, NombreArchivo = remoto.NombreArchivo,
                        TamanoBytes = remoto.TamanoBytes, NumeroVersion = remoto.NumeroVersion,
                        RutaLocalEncriptada = "", PendienteDescarga = true,
                        FechaAprobacion = remoto.FechaAprobacion, FechaSincronizacion = DateTime.UtcNow
                    };
                    db.Documentos.Add(local);
                }
                else
                {
                    local.VersionId = remoto.VersionId;
                    local.NumeroVersion = remoto.NumeroVersion;
                    local.PendienteDescarga = true;
                    local.FechaSincronizacion = DateTime.UtcNow;
                }
                await db.SaveChangesAsync(ct);
                _logger.LogInformation("Doc {Id} metadatos guardados", remoto.DocumentoId);

                // 2. Intentar descargar PDF (best-effort)
                try
                {
                    var context = ResilienceContextPool.Shared.Get(ct);
                    context.Properties.Set(LoggerKey, _logger);
                    await RetryPipeline.ExecuteAsync(async execCtx =>
                    {
                        var r = await _httpClient.GetAsync(remoto.RutaDescarga, execCtx.CancellationToken);
                        r.EnsureSuccessStatusCode();
                        await using var s = await r.Content.ReadAsStreamAsync(execCtx.CancellationToken);
                        var ruta = await _fileStorage.SaveEncryptedAsync(s, remoto.NombreArchivo);
                        local.RutaLocalEncriptada = ruta;
                        local.PendienteDescarga = false;
                        await db.SaveChangesAsync(execCtx.CancellationToken);
                        _logger.LogInformation("Doc {Id} PDF OK: {Ruta}", remoto.DocumentoId, ruta);
                    }, context);
                }
                catch (Exception pdfEx)
                {
                    _logger.LogWarning(pdfEx, "Doc {Id} PDF falló. Metadatos guardados.", remoto.DocumentoId);
                }

                // Join table
                var idsRemotos = remoto.Componentes.Select(c => c.Id).ToHashSet();
                var idsActuales = await db.DocumentosComponentes
                    .Where(dc => dc.DocumentoId == remoto.DocumentoId)
                    .Select(dc => dc.ComponenteId).ToListAsync(ct);

                foreach (var cid in idsRemotos.Where(id => !idsActuales.Contains(id)))
                    db.DocumentosComponentes.Add(new DocumentoComponenteLocal { DocumentoId = remoto.DocumentoId, ComponenteId = cid });

                await db.SaveChangesAsync(ct);
                ok++;
            }
            catch (OperationCanceledException) when (ct.IsCancellationRequested) { throw; }
            catch (Exception ex)
            {
                fail++;
                _logger.LogError(ex, "Error descargando {DocId}: {Titulo}. Inner: {Inner}",
                    remoto.DocumentoId, remoto.Titulo, ex.InnerException?.Message);
            }
        }
        if (fail > 0) _logger.LogWarning("Sync parcial: {Ok}/{Total}, {Fail} fallidos", ok, total, fail);
    }

    private static void Reportar(IProgress<SyncProgressInfo>? p, SyncFase f, string m, int t = 0, int pr = 0, int fa = 0)
        => p?.Report(new SyncProgressInfo { Fase = f, Mensaje = m, TotalDocumentos = t, Procesados = pr, Fallidos = fa });
}
