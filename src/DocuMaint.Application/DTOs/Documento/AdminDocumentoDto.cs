namespace DocuMaint.Application.DTOs.Documento;

public record AdminDocumentoDto
{
    public Guid Id { get; init; }
    public string FileName { get; init; } = null!;
    public string Title { get; init; } = null!;
    public string EquipmentCode { get; init; } = null!;
    public string EquipmentName { get; init; } = null!;
    public string CategoryName { get; init; } = null!;
    public string ComponentNames { get; init; } = null!;
    public DateTime UploadDate { get; init; }
    public string Status { get; init; } = null!;
    public int VersionNumber { get; init; }
    public Guid VersionId { get; init; }
    public DateTime ActiveVersionDate { get; init; }
}
