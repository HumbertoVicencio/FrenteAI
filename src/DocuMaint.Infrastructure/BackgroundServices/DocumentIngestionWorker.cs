using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Hosting;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.BackgroundServices;

public class DocumentIngestionWorker : BackgroundService
{
    private readonly IDocumentIngestionChannel _channel;
    private readonly IServiceScopeFactory _scopeFactory;
    private readonly ILogger<DocumentIngestionWorker> _logger;

    public DocumentIngestionWorker(
        IDocumentIngestionChannel channel,
        IServiceScopeFactory scopeFactory,
        ILogger<DocumentIngestionWorker> logger)
    {
        _channel = channel;
        _scopeFactory = scopeFactory;
        _logger = logger;
    }

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        Console.WriteLine("[Worker] ═══════════════════════════════════════");
        Console.WriteLine("[Worker] DocumentIngestionWorker ARRANCANDO");
        Console.WriteLine("[Worker] Esperando mensajes en el canal...");
        Console.WriteLine("[Worker] ═══════════════════════════════════════");
        _logger.LogInformation("[Worker] Iniciado. Escuchando canal de ingesta...");

        await foreach (var documentoId in _channel.ReadAllAsync(stoppingToken))
        {
            Console.WriteLine($"[Worker] ⮜ Canal: RECIBIDO DocumentoId={documentoId}");

            try
            {
                await ProcesarDocumentoAsync(documentoId, stoppingToken);
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                Console.WriteLine("[Worker] Cancelación solicitada. Finalizando...");
                break;
            }
            catch (Exception ex)
            {
                Console.WriteLine($"[Worker] ⚠ ERROR FATAL procesando {documentoId}: {ex}");
                _logger.LogError(ex, "[Worker] Error procesando documento {DocumentoId}", documentoId);
            }
        }

        Console.WriteLine("[Worker] DocumentIngestionWorker detenido");
        _logger.LogInformation("[Worker] Detenido.");
    }

    private async Task ProcesarDocumentoAsync(Guid documentoId, CancellationToken ct)
    {
        Console.WriteLine($"[Worker] ═══ Iniciando procesamiento del DocumentoId: {documentoId} ═══");

        using var scope = _scopeFactory.CreateScope();
        var db = scope.ServiceProvider.GetRequiredService<AppDbContext>();
        var pdfProcessor = scope.ServiceProvider.GetRequiredService<IPdfProcessingService>();
        var embeddingService = scope.ServiceProvider.GetRequiredService<IEmbeddingService>();
        var vectorStore = scope.ServiceProvider.GetRequiredService<IVectorStoreService>();
        var pdfStorage = scope.ServiceProvider.GetRequiredService<IPdfStorageService>();

        Console.WriteLine("[Worker] Paso 1/7: Buscando versión aprobada en BD (IgnoreQueryFilters)...");
        _logger.LogInformation("[Worker] Paso 1/7: Buscando versión aprobada para {DocId}", documentoId);

        var version = await db.DocumentoVersiones
            .IgnoreQueryFilters()
            .Include(v => v.Documento)
                .ThenInclude(d => d.DocumentoComponentes)
            .Include(v => v.Documento)
                .ThenInclude(d => d.Equipo)
            .FirstOrDefaultAsync(
                v => v.DocumentoId == documentoId && v.Estado == VersionStatus.Approved, ct);

        if (version is null)
        {
            Console.WriteLine($"[Worker] ⚠ ADVERTENCIA: No se encontró versión aprobada para DocId={documentoId}");
            _logger.LogWarning("[Worker] Sin versión aprobada para {DocId}", documentoId);
            return;
        }

        Console.WriteLine($"[Worker] ✓ Versión encontrada: DocId={documentoId}, v{version.NumeroVersion}, " +
            $"Título=\"{version.Documento.Titulo}\", EmpresaId={version.Documento.EmpresaId}, " +
            $"EquipoId={version.Documento.EquipoId}, Ruta={version.RutaAlmacenamiento}");

        try
        {
            Console.WriteLine("[Worker] Paso 2/7: Leyendo texto del PDF...");
            _logger.LogInformation("[Worker] Paso 2/7: Extrayendo texto del PDF");

            var pdfStream = await pdfStorage.GetAsync(version.RutaAlmacenamiento, ct);
            Console.WriteLine($"[Worker]   PDF stream: {pdfStream.Length} bytes");

            var textoCompleto = await pdfProcessor.ExtraerTextoAsync(pdfStream, ct);
            Console.WriteLine($"[Worker] ✓ Texto extraído: {textoCompleto?.Length ?? 0} caracteres");
            _logger.LogInformation("[Worker] Texto extraído: {Chars} caracteres", textoCompleto?.Length ?? 0);

            Console.WriteLine("[Worker] Paso 3/7: Generando fragmentos (chunks)...");
            _logger.LogInformation("[Worker] Paso 3/7: Fragmentando texto");

            var chunks = pdfProcessor.Fragmentar(textoCompleto ?? string.Empty, maxPalabras: 1500, solapamiento: 200);
            Console.WriteLine($"[Worker] ✓ Fragmentos generados: {chunks.Count} chunks");
            _logger.LogInformation("[Worker] Fragmentos: {Count} chunks", chunks.Count);

            if (chunks.Count == 0)
            {
                Console.WriteLine("[Worker] ⚠ ADVERTENCIA: 0 chunks. PDF sin texto extraíble.");
                _logger.LogWarning("[Worker] 0 chunks para {DocId}", documentoId);
                return;
            }

            Console.WriteLine("[Worker] Paso 4/7: Generando embeddings con OpenAI...");
            _logger.LogInformation("[Worker] Paso 4/7: Llamando a OpenAI para {Count} embeddings", chunks.Count);

            var textosChunks = chunks.Select(c => c.Texto).ToList();
            var embeddings = await embeddingService.GenerarEmbeddingsAsync(textosChunks, ct);

            Console.WriteLine($"[Worker] ✓ Embeddings generados: {embeddings.Count} vectores " +
                $"(dim={embeddings[0].Length})");
            _logger.LogInformation("[Worker] Embeddings: {Count} vectores, {Dim}d",
                embeddings.Count, embeddings[0].Length);

            Console.WriteLine("[Worker] Paso 5/7: Construyendo metadata para Pinecone...");
            _logger.LogInformation("[Worker] Paso 5/7: Construyendo metadata");

            var metadata = new VectorMetadata
            {
                DocumentoId = documentoId,
                VersionId = version.Id,
                CategoriaId = version.Documento.CategoriaId,
                EquipoId = version.Documento.EquipoId,
                ComponentesIds = version.Documento.DocumentoComponentes
                    .Select(dc => dc.ComponenteId).ToList(),
                EmpresaId = version.Documento.EmpresaId,
                FaenaId = version.Documento.FaenaId,
                VectorNamespaceId = version.VectorNamespaceId!,
                DocumentoTitulo = version.Documento.Titulo,
                EquipoNombre = version.Documento.Equipo?.Nombre ?? ""
            };

            Console.WriteLine($"[Worker]   EmpresaId={metadata.EmpresaId}, EquipoId={metadata.EquipoId}, " +
                $"ComponentesIds=[{string.Join(",", metadata.ComponentesIds)}], FaenaId={metadata.FaenaId}, " +
                $"Namespace={metadata.VectorNamespaceId}");

            Console.WriteLine("[Worker] Paso 6/7: Enviando vectores a Pinecone...");
            _logger.LogInformation("[Worker] Paso 6/7: Enviando {Count} vectores a Pinecone",
                embeddings.Count);

            await vectorStore.UpsertarLoteAsync(metadata, embeddings, chunks, ct);

            Console.WriteLine($"[Worker] ✓ Pinecone respondió OK. {chunks.Count} chunks indexados.");
            _logger.LogInformation("[Worker] ✓ Pinecone OK: {Count} chunks", chunks.Count);

            Console.WriteLine("[Worker] Paso 7/7: Limpiando vectores obsoletos...");
            await EliminarVectoresObsoletosAsync(db, vectorStore, documentoId, ct);
            Console.WriteLine("[Worker] ✓ Limpieza completada.");
        }
        catch (Exception ex)
        {
            Console.WriteLine($"[Worker] ⚠ EXCEPCIÓN en procesamiento de DocId={documentoId}:");
            Console.WriteLine($"[Worker]   Tipo: {ex.GetType().FullName}");
            Console.WriteLine($"[Worker]   Mensaje: {ex.Message}");
            Console.WriteLine($"[Worker]   StackTrace:");
            Console.WriteLine($"[Worker]   {ex}");
            if (ex.InnerException is not null)
            {
                Console.WriteLine($"[Worker]   InnerException: {ex.InnerException.Message}");
                Console.WriteLine($"[Worker]   Inner StackTrace: {ex.InnerException}");
            }
            _logger.LogError(ex, "[Worker] EXCEPCIÓN en DocId={DocId}: {Error}", documentoId, ex.Message);
        }

        Console.WriteLine($"[Worker] ═══ Fin procesamiento DocId={documentoId} ═══");
    }

    private async Task EliminarVectoresObsoletosAsync(
        AppDbContext db,
        IVectorStoreService vectorStore,
        Guid documentoId,
        CancellationToken ct)
    {
        var obsoletos = await db.DocumentoVersiones
            .Where(v => v.DocumentoId == documentoId
                     && v.Estado == VersionStatus.Archived
                     && v.VectorNamespaceId != null)
            .ToListAsync(ct);

        foreach (var obs in obsoletos)
        {
            await vectorStore.ActualizarEstadoAsync(obs.VectorNamespaceId!, "obsoleto", ct);
            obs.LimpiarVectorNamespace();
            Console.WriteLine($"[Worker]   Soft-delete ns={obs.VectorNamespaceId} -> estado=obsoleto");
        }

        if (obsoletos.Count > 0)
            await db.SaveChangesAsync(ct);
    }
}
