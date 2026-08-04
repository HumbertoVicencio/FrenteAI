using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using DocuMaint.Domain.Constants;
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
        _logger.LogInformation("[Worker] DocumentIngestionWorker iniciado. Escuchando canal de ingesta...");

        await foreach (var documentoId in _channel.ReadAllAsync(stoppingToken))
        {
            _logger.LogInformation("[Worker] Recibido DocumentoId={DocumentoId}", documentoId);

            try
            {
                await ProcesarDocumentoAsync(documentoId, stoppingToken);
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                _logger.LogInformation("[Worker] Cancelación solicitada. Finalizando...");
                break;
            }
            catch (Exception ex)
            {
                _logger.LogError(ex, "[Worker] Error fatal procesando documento {DocumentoId}: {Error}", documentoId, ex.Message);
            }
        }

        _logger.LogInformation("[Worker] DocumentIngestionWorker detenido.");
    }

    private async Task ProcesarDocumentoAsync(Guid documentoId, CancellationToken ct)
    {
        _logger.LogInformation("[Worker] Iniciando procesamiento del DocumentoId: {DocumentoId}", documentoId);

        using var scope = _scopeFactory.CreateScope();
        var db = scope.ServiceProvider.GetRequiredService<AppDbContext>();
        var pdfProcessor = scope.ServiceProvider.GetRequiredService<IPdfProcessingService>();
        var embeddingService = scope.ServiceProvider.GetRequiredService<IEmbeddingService>();
        var vectorStore = scope.ServiceProvider.GetRequiredService<IVectorStoreService>();
        var pdfStorage = scope.ServiceProvider.GetRequiredService<IPdfStorageService>();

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
            _logger.LogWarning("[Worker] No se encontró versión aprobada para DocId={DocId}", documentoId);
            return;
        }

        _logger.LogInformation("[Worker] Versión encontrada: DocId={DocId}, v{Version}, Título={Titulo}", 
            documentoId, version.NumeroVersion, version.Documento.Titulo);

        try
        {
            _logger.LogInformation("[Worker] Paso 2/7: Extrayendo texto del PDF");

            var pdfStream = await pdfStorage.GetAsync(version.RutaAlmacenamiento, ct);
            var textoCompleto = await pdfProcessor.ExtraerTextoAsync(pdfStream, ct);
            
            _logger.LogInformation("[Worker] Texto extraído: {Chars} caracteres", textoCompleto?.Length ?? 0);

            _logger.LogInformation("[Worker] Paso 3/7: Fragmentando texto");
            // Antes 1500/200: chunks de ~9.000 caracteres que cubrían demasiados temas del
            // manual a la vez, así que un mismo chunk terminaba ganando la búsqueda vectorial
            // para preguntas muy distintas — y como QnaController solo muestra los primeros 300
            // caracteres del chunk ganador como "fragmento citado", el técnico veía siempre el
            // mismo extracto sin importar la pregunta. Chunks más chicos y focalizados mejoran
            // la precisión de la búsqueda y hacen que la cita mostrada sea representativa.
            var chunks = pdfProcessor.Fragmentar(textoCompleto ?? string.Empty, maxPalabras: 350, solapamiento: 50);
            
            if (chunks.Count == 0)
            {
                _logger.LogWarning("[Worker] 0 chunks generados para {DocId}. PDF sin contenido extraíble.", documentoId);
                return;
            }

            _logger.LogInformation("[Worker] Paso 4/7: Generando {Count} embeddings con OpenAI", chunks.Count);
            var textosChunks = chunks.Select(c => c.Texto).ToList();
            var embeddings = await embeddingService.GenerarEmbeddingsAsync(textosChunks, ct);

            _logger.LogInformation("[Worker] Embeddings generados: {Count} vectores", embeddings.Count);

            _logger.LogInformation("[Worker] Paso 5/7: Construyendo metadata para Pinecone");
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

            _logger.LogInformation("[Worker] Paso 6/7: Enviando {Count} vectores a Pinecone", embeddings.Count);
            await vectorStore.UpsertarLoteAsync(metadata, embeddings, chunks, ct);

            _logger.LogInformation("[Worker] Pinecone indexación exitosa: {Count} chunks indexados.", chunks.Count);

            _logger.LogInformation("[Worker] Paso 7/7: Limpiando vectores obsoletos...");
            await EliminarVectoresObsoletosAsync(db, vectorStore, documentoId, ct);
            _logger.LogInformation("[Worker] Limpieza completada.");
        }
        catch (Exception ex)
        {
            _logger.LogError(ex, "[Worker] Excepción en procesamiento de DocId={DocId}: {Error}", documentoId, ex.Message);
        }

        _logger.LogInformation("[Worker] Fin procesamiento DocId={DocumentoId}", documentoId);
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
            await vectorStore.ActualizarEstadoAsync(obs.VectorNamespaceId!, VectorStateConstants.Archived, ct);
            obs.LimpiarVectorNamespace();
            _logger.LogInformation("[Worker] Soft-delete obsoleto: namespace={Namespace}", obs.VectorNamespaceId);
        }

        if (obsoletos.Count > 0)
            await db.SaveChangesAsync(ct);
    }
}
