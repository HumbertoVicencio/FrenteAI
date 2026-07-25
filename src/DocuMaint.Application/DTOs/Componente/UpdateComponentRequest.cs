namespace DocuMaint.Application.DTOs.Componente;

public record UpdateComponentRequest
{
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
}
