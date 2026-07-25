namespace DocuMaint.Application.DTOs.Documento;

public record PendingDocumentDto
{
    public Guid DocumentoId { get; init; }
    public Guid VersionId { get; init; }
    public string Title { get; init; } = null!;
    public string FileName { get; init; } = null!;
    public long SizeBytes { get; init; }
    public int VersionNumber { get; init; }

    public string CategoryName { get; init; } = null!;
    public string EquipmentCode { get; init; } = null!;
    public string EquipmentName { get; init; } = null!;
    public List<ComponenteResumenDto> Components { get; init; } = new();

    public string CreatedBy { get; init; } = null!;
    public DateTime CreatedAt { get; init; }
}
