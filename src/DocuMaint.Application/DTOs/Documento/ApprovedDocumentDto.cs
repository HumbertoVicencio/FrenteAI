namespace DocuMaint.Application.DTOs.Documento;

public record ApprovedDocumentDto
{
    public Guid DocumentoId { get; init; }
    public Guid VersionId { get; init; }
    public string Title { get; init; } = null!;
    public string FileName { get; init; } = null!;
    public long SizeBytes { get; init; }
    public int VersionNumber { get; init; }
    public DateTime ApprovalDate { get; init; }

    public string CategoryName { get; init; } = null!;
    public Guid CategoryId { get; init; }
    public string EquipmentCode { get; init; } = null!;
    public string EquipmentName { get; init; } = null!;
    public Guid EquipmentId { get; init; }
    public List<ComponenteResumenDto> Components { get; init; } = new();

    public string DownloadUrl { get; init; } = null!;
}
