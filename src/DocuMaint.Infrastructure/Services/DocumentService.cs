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
        return await _db.DocumentoVersiones.Where(v => v.Estado == VersionStatus.Pending)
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
            var version = await _db.DocumentoVersiones.Include(v => v.Documento)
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
        var version = await _db.DocumentoVersiones.Include(v => v.Documento)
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
        // Sin IgnoreQueryFilters(): el único query filter de Document es el de aislamiento
        // por tenant (Empresa/Faena) — quitarlo acá filtraba documentos de TODAS las
        // empresas a cualquier usuario autenticado.
        var query = _db.DocumentoVersiones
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
        // Sin IgnoreQueryFilters(): mismo motivo que GetDocumentosParaSincronizarAsync — el
        // query filter de Document es el aislamiento por tenant, no debe saltarse acá.
        var query = _db.DocumentoVersiones
            .Include(v => v.Documento).ThenInclude(d => d.DocumentoComponentes)
            .ThenInclude(dc => dc.Componente)
            .Include(v => v.Documento).ThenInclude(d => d.Categoria)
            .Include(v => v.Documento).ThenInclude(d => d.Equipo)
            .Where(v => v.Estado == VersionStatus.Approved)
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
            .Include(d => d.DocumentoComponentes).ThenInclude(dc => dc.Componente)
            .Include(d => d.Versiones)
            .OrderByDescending(d => d.Versiones.Max(v => v.FechaCreacion))
            .Skip(skip).Take(take)
            .ToListAsync(ct);

        return documentos
            .Select(d => new AdminDocumentoDto
            {
                Id = d.Id,
                FileName = d.NombreArchivo,
                Title = d.Titulo,
                EquipmentName = d.Equipo.Nombre,
                ComponentNames = string.Join(", ",
                    d.DocumentoComponentes.Select(dc => dc.Componente.Nombre)),
                UploadDate = d.Versiones.Min(v => v.FechaCreacion),
                Status = d.Versiones.Any(v => v.Estado == VersionStatus.Approved)
                    ? "Activo"
                    : d.Versiones.Any(v => v.Estado == VersionStatus.Archived)
                        ? "Obsoleto"
                        : "Pendiente",
                VersionId = d.Versiones
                    .OrderByDescending(v => v.NumeroVersion)
                    .Select(v => v.Id)
                    .FirstOrDefault(),
                VersionNumber = d.Versiones.Max(v => v.NumeroVersion)
            })
            .ToList();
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

    private static void ValidarPdf(Stream stream, string fileName)
    {
        if (stream.Length == 0) throw new ArgumentException("El archivo está vacío.");
        if (!Path.GetExtension(fileName).Equals(".pdf", StringComparison.OrdinalIgnoreCase))
            throw new ArgumentException("Solo se permiten archivos PDF.");
    }
}
