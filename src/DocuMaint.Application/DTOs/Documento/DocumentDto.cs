namespace DocuMaint.Application.DTOs.Documento;

public record DocumentDto
{
    public Guid Id { get; init; }
    public string Title { get; init; } = null!;
    public string FileName { get; init; } = null!;
    public long SizeBytes { get; init; }
    public bool IsActive { get; init; }
    public DateTime CreatedAt { get; init; }

    public Guid CategoryId { get; init; }
    public string CategoryName { get; init; } = null!;

    public Guid EquipmentId { get; init; }
    public string EquipmentCode { get; init; } = null!;
    public string EquipmentName { get; init; } = null!;

    public List<ComponenteResumenDto> Components { get; init; } = new();
    public DocumentVersionDto? ActiveVersion { get; init; }
    public List<DocumentVersionDto> VersionHistory { get; init; } = new();
}
