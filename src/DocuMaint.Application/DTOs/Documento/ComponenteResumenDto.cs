namespace DocuMaint.Application.DTOs.Documento;

public record ComponenteResumenDto
{
    public Guid Id { get; init; }
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
}
