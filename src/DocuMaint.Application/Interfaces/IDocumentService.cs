using DocuMaint.Application.DTOs.Documento;

namespace DocuMaint.Application.Interfaces;

public interface IDocumentService
{
    Task<DocumentDto> UploadAsync(Stream pdfStream, string fileName, UploadDocumentRequest metadata, Guid usuarioId, CancellationToken ct = default);
    Task<DocumentDto> GetByIdAsync(Guid documentoId, CancellationToken ct = default);
    Task<List<PendingDocumentDto>> GetPendientesAsync(CancellationToken ct = default);
    Task<DocumentVersionDto> AprobarAsync(Guid versionId, ApproveRejectRequest request, Guid validadorId, CancellationToken ct = default);
    Task<DocumentVersionDto> RechazarAsync(Guid versionId, ApproveRejectRequest request, Guid validadorId, CancellationToken ct = default);
    Task<List<ApprovedDocumentDto>> GetDocumentosParaSincronizarAsync(DateTime? desde = null, CancellationToken ct = default);
    Task<List<ApprovedDocumentDto>> BuscarDocumentosAprobadosAsync(string? query, CancellationToken ct = default);
    Task<Stream> GetPdfStreamAsync(Guid versionId, CancellationToken ct = default);
    Task<Stream> GetPdfStreamByDocumentoIdAsync(Guid documentoId, CancellationToken ct = default);
    Task<List<AdminDocumentoDto>> ObtenerTodosParaAdminAsync(int skip = 0, int take = 50, CancellationToken ct = default);
    Task<List<DocumentVersionDto>> ObtenerHistorialVersionesAsync(Guid documentoId, CancellationToken ct = default);
    Task MarcarRagComoObsoletoAsync(Guid documentoId, Guid usuarioId, CancellationToken ct = default);
    Task ReactivarRagAsync(Guid documentoId, Guid usuarioId, CancellationToken ct = default);
    Task<int> ReencolarTodosParaReindexacionAsync(CancellationToken ct = default);
}
