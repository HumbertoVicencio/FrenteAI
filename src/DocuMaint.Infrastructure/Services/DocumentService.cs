using AutoMapper;
using AutoMapper.QueryableExtensions;
using DocuMaint.Application.DTOs.Documento;
using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Constants;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using DocuMaint.Domain.Interfaces;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.Services;

public class DocumentService : IDocumentService
{
    private readonly AppDbContext _db;
    private readonly IPdfStorageService _storage;
    private readonly IDocumentIngestionChannel _ingestionChannel;
    private readonly IVectorStoreService _vectorStore;
    private readonly ITenantProvider _tenant;
    private readonly IMapper _mapper;
    private readonly ILogger<DocumentService> _logger;

    public DocumentService(AppDbContext db, IPdfStorageService storage,
        IDocumentIngestionChannel ingestionChannel, IVectorStoreService vectorStore,
        ITenantProvider tenant, IMapper mapper, ILogger<DocumentService> logger)
    {
        _db = db;
        _storage = storage;
        _ingestionChannel = ingestionChannel;
        _vectorStore = vectorStore;
        _tenant = tenant;
        _mapper = mapper;
        _logger = logger;
    }

    public async Task<DocumentDto> UploadAsync(Stream pdfStream, string fileName,
        UploadDocumentRequest metadata, Guid usuarioId, CancellationToken ct = default)
    {
        ValidarPdf(pdfStream, fileName);

        if (metadata.DocumentoId.HasValue)
            return await UploadVersionAsync(pdfStream, fileName, metadata, usuarioId, ct);

        await using var transaction = await _db.Database.BeginTransactionAsync(ct);
        try
        {
            var documento = new Document(_tenant.EmpresaActualId, _tenant.FaenaActualId,
                metadata.CategoryId, metadata.EquipmentId, metadata.Title, fileName,
                pdfStream.Length, usuarioId);

            foreach (var cid in metadata.ComponentIds.Distinct())
                documento.DocumentoComponentes.Add(new DocumentComponent(documento.Id, cid, usuarioId));

            var ruta = await _storage.SaveAsync(fileName, pdfStream, ct);
            var version = new DocumentVersion(documento.Id, 1, ruta, usuarioId);
            documento.Versiones.Add(version);
            _db.Documentos.Add(documento);
            await _db.SaveChangesAsync(ct);
            await transaction.CommitAsync(ct);
            return await GetByIdAsync(documento.Id, ct);
        }
        catch
        {
            await transaction.RollbackAsync(ct);
            throw;
        }
    }

    private async Task<DocumentDto> UploadVersionAsync(Stream pdfStream, string fileName,
        UploadDocumentRequest metadata, Guid usuarioId, CancellationToken ct)
    {
        var documento = await _db.Documentos
            .Include(d => d.Versiones)
            .FirstOrDefaultAsync(d => d.Id == metadata.DocumentoId, ct)
            ?? throw new KeyNotFoundException($"Documento {metadata.DocumentoId} no encontrado.");

        await using var transaction = await _db.Database.BeginTransactionAsync(ct);
        try
        {
            var nuevaVersionNum = documento.Versiones.Max(v => v.NumeroVersion) + 1;
            var ruta = await _storage.SaveAsync(fileName, pdfStream, ct);
            var version = new DocumentVersion(documento.Id, nuevaVersionNum, ruta, usuarioId);
            documento.Versiones.Add(version);
            // documento ya existía (se cargó de la BD, estado Unchanged) — a diferencia de
            // UploadAsync (documento nuevo, Added, cuya cascada marca correctamente Added a
            // toda su gráfica de hijos nuevos), acá EF Core no tiene cómo inferir que esta
            // versión es nueva: su clave (Guid) ya viene asignada por el constructor
            // (EntityBase), así que el fixup por navegación la marcaba Modified en vez de
            // Added — un UPDATE contra una fila que no existe, 0 filas afectadas,
            // DbUpdateConcurrencyException. Agregarla explícitamente al DbSet fuerza el estado
            // correcto sin depender de esa inferencia.
            _db.DocumentoVersiones.Add(version);
            await _db.SaveChangesAsync(ct);
            await transaction.CommitAsync(ct);
            return await GetByIdAsync(documento.Id, ct);
        }
        catch
        {
            await transaction.RollbackAsync(ct);
            throw;
        }
    }

    public async Task<DocumentDto> GetByIdAsync(Guid documentoId, CancellationToken ct = default)
    {
        var doc = await _db.Documentos.Include(d => d.Categoria).Include(d => d.Equipo)
            .Include(d => d.DocumentoComponentes).ThenInclude(dc => dc.Componente)
            .Include(d => d.Versiones).FirstOrDefaultAsync(d => d.Id == documentoId, ct)
            ?? throw new KeyNotFoundException($"Documento {documentoId} no encontrado.");

        var dto = _mapper.Map<DocumentDto>(doc);
        return dto with 
        { 
            VersionHistory = doc.Versiones.OrderByDescending(v => v.NumeroVersion)
                .Select(v => _mapper.Map<DocumentVersionDto>(v)).ToList() 
        };
    }

    public async Task<List<PendingDocumentDto>> GetPendientesAsync(CancellationToken ct = default)
    {
        // El query filter global de Document (aislamiento por tenant) NO se aplica acá: EF Core
        // no lo propaga a través de una navegación requerida (Documento) llegada desde una
        // consulta cuya raíz es DocumentoVersiones, que no tiene filtro propio. Se repite
        // explícito el mismo chequeo Empresa/Faena que ya define AppDbContext.OnModelCreating —
        // sin esto, un validador veía pendientes de cualquier faena de la empresa.
        return await _db.DocumentoVersiones
            .Where(v => v.Estado == VersionStatus.Pending
                     && v.Documento.EmpresaId == _tenant.EmpresaActualId
                     && (v.Documento.FaenaId == null || v.Documento.FaenaId == _tenant.FaenaActualId))
            .Include(v => v.Documento).ThenInclude(d => d.Categoria)
            .Include(v => v.Documento).ThenInclude(d => d.Equipo)
            .Include(v => v.Documento).ThenInclude(d => d.DocumentoComponentes)
            .ThenInclude(dc => dc.Componente).OrderBy(v => v.FechaCreacion)
            .Select(v => new PendingDocumentDto
            {
                DocumentoId = v.Documento.Id, VersionId = v.Id, Title = v.Documento.Titulo,
                FileName = v.Documento.NombreArchivo, SizeBytes = v.Documento.TamanoBytes,
                VersionNumber = v.NumeroVersion, CategoryName = v.Documento.Categoria.Nombre,
                EquipmentCode = v.Documento.Equipo.Codigo, EquipmentName = v.Documento.Equipo.Nombre,
                Components = v.Documento.DocumentoComponentes.Select(dc => new ComponenteResumenDto
                { Id = dc.Componente.Id, Code = dc.Componente.Codigo, Name = dc.Componente.Nombre }).ToList(),
                CreatedBy = v.Documento.UsuarioCreador!.NombreCompleto, CreatedAt = v.FechaCreacion
            }).ToListAsync(ct);
    }

    public async Task<DocumentVersionDto> AprobarAsync(Guid versionId, ApproveRejectRequest request,
        Guid validadorId, CancellationToken ct = default)
    {
        await using var transaction = await _db.Database.BeginTransactionAsync(ct);

        try
        {
            // Mismo hueco que GetPendientesAsync/BuscarDocumentosAprobadosAsync: el filtro
            // global de Document no se propaga a través del Include desde una raíz
            // (DocumentoVersiones) sin filtro propio. Sin este chequeo explícito, un validador
            // podía aprobar/rechazar una versión de OTRA empresa con solo conocer su GUID —
            // acá el impacto es peor que en un listado (una escritura cross-tenant, no solo
            // datos visibles de más).
            var version = await _db.DocumentoVersiones.Include(v => v.Documento)
                .Where(v => v.Documento.EmpresaId == _tenant.EmpresaActualId
                         && (v.Documento.FaenaId == null || v.Documento.FaenaId == _tenant.FaenaActualId))
                .FirstOrDefaultAsync(v => v.Id == versionId, ct)
                ?? throw new KeyNotFoundException($"Versión {versionId} no encontrada.");

            var namespaceId = $"doc-{version.DocumentoId}-v{version.NumeroVersion}";

            var anteriores = await _db.DocumentoVersiones
                .Where(v => v.DocumentoId == version.DocumentoId
                         && v.Estado == VersionStatus.Approved)
                .ToListAsync(ct);

            foreach (var ant in anteriores)
            {
                if (ant.VectorNamespaceId is not null)
                {
                    await _vectorStore.ActualizarEstadoAsync(
                        ant.VectorNamespaceId, VectorStateConstants.Archived, ct);
                }
                ant.Archivar(validadorId);
            }

            version.Aprobar(validadorId, namespaceId);
            await _db.SaveChangesAsync(ct);
            await transaction.CommitAsync(ct);

            _logger.LogInformation("[Worker] Canal: DocumentoId={DocId} encolado", version.DocumentoId);
            await _ingestionChannel.WriteAsync(version.DocumentoId, ct);

            return _mapper.Map<DocumentVersionDto>(version);
        }
        catch
        {
            await transaction.RollbackAsync(ct);
            throw;
        }
    }

    public async Task<DocumentVersionDto> RechazarAsync(Guid versionId, ApproveRejectRequest request,
        Guid validadorId, CancellationToken ct = default)
    {
        // Mismo chequeo explícito que AprobarAsync — ver comentario ahí.
        var version = await _db.DocumentoVersiones.Include(v => v.Documento)
            .Where(v => v.Documento.EmpresaId == _tenant.EmpresaActualId
                     && (v.Documento.FaenaId == null || v.Documento.FaenaId == _tenant.FaenaActualId))
            .FirstOrDefaultAsync(v => v.Id == versionId, ct)
            ?? throw new KeyNotFoundException($"Versión {versionId} no encontrada.");
        version.Rechazar(validadorId, request.Notas ?? "Rechazada sin comentarios.");
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<DocumentVersionDto>(version);
    }

    public async Task<List<ApprovedDocumentDto>> GetDocumentosParaSincronizarAsync(
        DateTime? desde = null, CancellationToken ct = default)
    {
        // Solo documentos activos (Approved). Archived/Rejected se excluyen de la Biblioteca.
        // El query filter global de Document (aislamiento Empresa/Faena) NO se aplica acá: EF
        // Core no lo propaga a través de una navegación requerida (Documento) llegada desde una
        // raíz de consulta (DocumentoVersiones) sin filtro propio — se repite explícito el mismo
        // chequeo. Sin esto, un técnico veía manuales de cualquier faena de la empresa al
        // sincronizar, sin importar cuál tuviera activa.
        var query = _db.DocumentoVersiones
            .Where(v => v.Documento.EmpresaId == _tenant.EmpresaActualId
                     && (v.Documento.FaenaId == null || v.Documento.FaenaId == _tenant.FaenaActualId))
            .Include(v => v.Documento).ThenInclude(d => d.DocumentoComponentes)
            .ThenInclude(dc => dc.Componente).AsQueryable();

        if (desde.HasValue) 
        {
            query = query.Where(v => v.FechaModificacion >= desde.Value || v.FechaCreacion >= desde.Value);
        }

        query = query.Where(v => v.Estado == VersionStatus.Approved)
            .Include(v => v.Documento).ThenInclude(d => d.Categoria)
            .Include(v => v.Documento).ThenInclude(d => d.Equipo);

        var result = await query.OrderBy(v => v.Documento.Equipo.Codigo).ThenBy(v => v.Documento.Titulo)
            .Select(v => new ApprovedDocumentDto
            {
                DocumentoId = v.Documento.Id, VersionId = v.Id, Title = v.Documento.Titulo,
                FileName = v.Documento.NombreArchivo, SizeBytes = v.Documento.TamanoBytes,
                VersionNumber = v.NumeroVersion, ApprovalDate = v.FechaValidacion!.Value,
                CategoryName = v.Documento.Categoria.Nombre,
                CategoryId = v.Documento.CategoriaId,
                EquipmentCode = v.Documento.Equipo.Codigo, EquipmentName = v.Documento.Equipo.Nombre,
                EquipmentId = v.Documento.EquipoId,
                Components = v.Documento.DocumentoComponentes.Select(dc => new ComponenteResumenDto
                { Id = dc.Componente.Id, Code = dc.Componente.Codigo, Name = dc.Componente.Nombre }).ToList(),
                DownloadUrl = $"/api/documentos/{v.Id}/descargar"
            }).ToListAsync(ct);

        _logger.LogInformation("[SYNC API] Empresa={Empresa} Faena={Faena} -> {Count} docs",
            _tenant.EmpresaActualId, _tenant.FaenaActualId, result.Count);
        return result;
    }

    public async Task<List<ApprovedDocumentDto>> BuscarDocumentosAprobadosAsync(string? queryText, CancellationToken ct = default)
    {
        // Mismo motivo que GetDocumentosParaSincronizarAsync: el query filter global de Document
        // no se propaga a través del Include desde una raíz (DocumentoVersiones) sin filtro
        // propio, así que se repite explícito acá.
        var query = _db.DocumentoVersiones
            .Include(v => v.Documento).ThenInclude(d => d.DocumentoComponentes)
            .ThenInclude(dc => dc.Componente)
            .Include(v => v.Documento).ThenInclude(d => d.Categoria)
            .Include(v => v.Documento).ThenInclude(d => d.Equipo)
            .Where(v => v.Estado == VersionStatus.Approved
                     && v.Documento.EmpresaId == _tenant.EmpresaActualId
                     && (v.Documento.FaenaId == null || v.Documento.FaenaId == _tenant.FaenaActualId))
            .AsQueryable();

        if (!string.IsNullOrWhiteSpace(queryText))
        {
            var search = queryText.ToLower();
            query = query.Where(v => 
                v.Documento.Titulo.ToLower().Contains(search) || 
                (v.Documento.Equipo != null && v.Documento.Equipo.Codigo.ToLower().Contains(search)) ||
                (v.Documento.Equipo != null && v.Documento.Equipo.Nombre.ToLower().Contains(search)) ||
                (v.Documento.Categoria != null && v.Documento.Categoria.Nombre.ToLower().Contains(search)) ||
                v.Documento.DocumentoComponentes.Any(dc => dc.Componente.Nombre.ToLower().Contains(search))
            );
        }

        var result = await query.OrderBy(v => v.Documento.Equipo.Codigo).ThenBy(v => v.Documento.Titulo)
            .Select(v => new ApprovedDocumentDto
            {
                DocumentoId = v.Documento.Id, VersionId = v.Id, Title = v.Documento.Titulo,
                FileName = v.Documento.NombreArchivo, SizeBytes = v.Documento.TamanoBytes,
                VersionNumber = v.NumeroVersion, ApprovalDate = v.FechaValidacion!.Value,
                CategoryName = v.Documento.Categoria.Nombre,
                CategoryId = v.Documento.CategoriaId,
                EquipmentCode = v.Documento.Equipo.Codigo, EquipmentName = v.Documento.Equipo.Nombre,
                EquipmentId = v.Documento.EquipoId,
                Components = v.Documento.DocumentoComponentes.Select(dc => new ComponenteResumenDto
                { Id = dc.Componente.Id, Code = dc.Componente.Codigo, Name = dc.Componente.Nombre }).ToList(),
                DownloadUrl = $"/api/documentos/{v.Id}/descargar"
            }).ToListAsync(ct);

        return result;
    }

    public async Task<Stream> GetPdfStreamAsync(Guid versionId, CancellationToken ct = default)
    {
        var version = await _db.DocumentoVersiones.FindAsync(new object[] { versionId }, ct)
            ?? throw new KeyNotFoundException($"Versión {versionId} no encontrada.");

        return await _storage.GetAsync(version.RutaAlmacenamiento, ct);
    }

    public async Task<Stream> GetPdfStreamByDocumentoIdAsync(Guid documentoId, CancellationToken ct = default)
    {
        // Obtiene la última versión aprobada del documento para descarga desde el chat
        var version = await _db.DocumentoVersiones
            .Where(v => v.DocumentoId == documentoId && v.Estado == VersionStatus.Approved)
            .OrderByDescending(v => v.NumeroVersion)
            .FirstOrDefaultAsync(ct)
            ?? throw new KeyNotFoundException(
                $"No se encontró una versión aprobada para el documento {documentoId}.");

        return await _storage.GetAsync(version.RutaAlmacenamiento, ct);
    }

    public async Task<List<AdminDocumentoDto>> ObtenerTodosParaAdminAsync(int skip = 0, int take = 50, CancellationToken ct = default)
    {
        var documentos = await _db.Documentos
            .Include(d => d.Equipo)
            .Include(d => d.Categoria)
            .Include(d => d.DocumentoComponentes).ThenInclude(dc => dc.Componente)
            .Include(d => d.Versiones)
            .OrderByDescending(d => d.Versiones.Max(v => v.FechaCreacion))
            .Skip(skip).Take(take)
            .ToListAsync(ct);

        return documentos
            .Select(d =>
            {
                // La versión "activa" es la Approved vigente (a lo sumo una a la vez, ver
                // AprobarAsync), no simplemente la de mayor número — antes, al subir una nueva
                // versión (Pending), la tarjeta la mostraba de inmediato como "VERSIÓN ACTIVA"
                // (con la fecha de hoy) como si ya hubiera pasado la validación, cuando la
                // versión realmente vigente seguía siendo la anterior, ya aprobada.
                var ultimaVersion = d.Versiones.FirstOrDefault(v => v.Estado == VersionStatus.Approved)
                    ?? d.Versiones.OrderByDescending(v => v.NumeroVersion).First();
                return new AdminDocumentoDto
                {
                    Id = d.Id,
                    FileName = d.NombreArchivo,
                    Title = d.Titulo,
                    EquipmentCode = d.Equipo.Codigo,
                    EquipmentName = d.Equipo.Nombre,
                    CategoryName = d.Categoria.Nombre,
                    ComponentNames = string.Join(", ",
                        d.DocumentoComponentes.Select(dc => dc.Componente.Nombre)),
                    UploadDate = d.Versiones.Min(v => v.FechaCreacion),
                    Status = d.Versiones.Any(v => v.Estado == VersionStatus.Approved)
                        ? "Activo"
                        : d.Versiones.Any(v => v.Estado == VersionStatus.Archived)
                            ? "Obsoleto"
                            : "Pendiente",
                    VersionId = ultimaVersion.Id,
                    VersionNumber = ultimaVersion.NumeroVersion,
                    // Fecha en que la versión activa entró en vigencia: la de validación si ya
                    // fue aprobada/rechazada/archivada, o la de carga si sigue pendiente.
                    ActiveVersionDate = ultimaVersion.FechaValidacion ?? ultimaVersion.FechaCreacion
                };
            })
            .ToList();
    }

    public async Task<List<DocumentVersionDto>> ObtenerHistorialVersionesAsync(Guid documentoId, CancellationToken ct = default)
    {
        var versiones = await _db.DocumentoVersiones
            .Where(v => v.DocumentoId == documentoId)
            .OrderByDescending(v => v.NumeroVersion)
            .ToListAsync(ct);

        // DocumentVersion no tiene navegación EF a User (solo los Guid de EntityBase/ValidadorId) —
        // se resuelven los nombres a mano en vez de tocar el mapeo de AutoMapper de DocumentVersionDto,
        // que otros consumidores (GetByIdAsync/AprobarAsync/RechazarAsync) dejan deliberadamente en null.
        var usuarioIds = versiones
            .SelectMany(v => new[] { v.UsuarioCreadorId, v.ValidadorId })
            .Where(id => id.HasValue)
            .Select(id => id!.Value)
            .Distinct()
            .ToList();
        var nombresPorId = await _db.Usuarios
            .Where(u => usuarioIds.Contains(u.Id))
            .ToDictionaryAsync(u => u.Id, u => u.NombreCompleto, ct);

        return versiones.Select(v => new DocumentVersionDto
        {
            Id = v.Id,
            VersionNumber = v.NumeroVersion,
            Status = v.Estado.ToString(),
            NotasValidacion = v.NotasValidacion,
            CreatedAt = v.FechaCreacion,
            CreatedBy = v.UsuarioCreadorId.HasValue && nombresPorId.TryGetValue(v.UsuarioCreadorId.Value, out var creador)
                ? creador : "Desconocido",
            ValidationDate = v.FechaValidacion,
            ValidatedBy = v.ValidadorId.HasValue && nombresPorId.TryGetValue(v.ValidadorId.Value, out var validador)
                ? validador : null
        }).ToList();
    }

    public async Task MarcarRagComoObsoletoAsync(Guid documentoId, Guid usuarioId, CancellationToken ct = default)
    {
        var versionesActivas = await _db.DocumentoVersiones
            .Where(v => v.DocumentoId == documentoId
                     && v.Estado == VersionStatus.Approved
                     && v.VectorNamespaceId != null)
            .ToListAsync(ct);

        if (versionesActivas.Count == 0)
            return;

        foreach (var version in versionesActivas)
        {
            await _vectorStore.ActualizarEstadoAsync(version.VectorNamespaceId!, VectorStateConstants.Archived, ct);
            version.Archivar(usuarioId);
        }

        await _db.SaveChangesAsync(ct);
    }

    public async Task ReactivarRagAsync(Guid documentoId, Guid usuarioId, CancellationToken ct = default)
    {
        // Solo se reactiva la versión más reciente (por NumeroVersion) entre las archivadas
        // con vector namespace: es siempre la que se obsoletizó/archivó más recientemente
        // (AprobarAsync archiva la anterior aprobada cada vez que aprueba una nueva, así que
        // en cualquier momento hay a lo sumo una transición Approved->Archived por revertir).
        // Reactivar TODAS las archivadas dejaría más de una versión "Approved" al mismo
        // tiempo, violando el invariante de una sola versión aprobada por documento.
        var version = await _db.DocumentoVersiones
            .Where(v => v.DocumentoId == documentoId
                     && v.Estado == VersionStatus.Archived
                     && v.VectorNamespaceId != null)
            .OrderByDescending(v => v.NumeroVersion)
            .FirstOrDefaultAsync(ct);

        if (version is null)
            return;

        await _vectorStore.ActualizarEstadoAsync(version.VectorNamespaceId!, VectorStateConstants.Active, ct);
        version.Reactivar(usuarioId);

        await _db.SaveChangesAsync(ct);
    }

    // Reencola en el canal de ingesta TODOS los documentos ya aprobados/indexados de la
    // empresa actual, para que DocumentIngestionWorker los re-fragmente e re-indexe con la
    // config de chunking vigente (ej. tras reducir maxPalabras para citas más precisas en el
    // chat). Reutiliza el mismo pipeline de siempre (ProcesarDocumentoAsync busca la versión
    // Approved actual) — no hay lógica de reindexación separada. Como los nuevos chunks nunca
    // son MENOS que los actuales (solo se reduce el tamaño, nunca se agranda), el upsert por
    // id "{namespace}_chunk{i}" sobrescribe todo lo existente sin dejar vectores huérfanos.
    public async Task<int> ReencolarTodosParaReindexacionAsync(CancellationToken ct = default)
    {
        var documentoIds = await _db.DocumentoVersiones
            .IgnoreQueryFilters()
            .Where(v => v.Estado == VersionStatus.Approved
                     && v.VectorNamespaceId != null
                     && v.Documento.EmpresaId == _tenant.EmpresaActualId)
            .Select(v => v.DocumentoId)
            .ToListAsync(ct);

        foreach (var documentoId in documentoIds)
            await _ingestionChannel.WriteAsync(documentoId, ct);

        _logger.LogInformation(
            "Reindexación masiva: {Count} documentos reencolados para Empresa={EmpresaId}",
            documentoIds.Count, _tenant.EmpresaActualId);

        return documentoIds.Count;
    }

    private static void ValidarPdf(Stream stream, string fileName)
    {
        if (stream.Length == 0) throw new ArgumentException("El archivo está vacío.");
        if (!Path.GetExtension(fileName).Equals(".pdf", StringComparison.OrdinalIgnoreCase))
            throw new ArgumentException("Solo se permiten archivos PDF.");
    }
}
