namespace DocuMaint.Application.DTOs.Documento;

public record DocumentVersionDto
{
    public Guid Id { get; init; }
    public int VersionNumber { get; init; }
    public string Status { get; init; } = null!;
    public string? NotasValidacion { get; init; }
    public DateTime CreatedAt { get; init; }
    public string CreatedBy { get; init; } = null!;
    public DateTime? ValidationDate { get; init; }
    public string? ValidatedBy { get; init; }
}
