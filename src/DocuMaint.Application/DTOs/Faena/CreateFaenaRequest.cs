namespace DocuMaint.Application.DTOs.Faena;

public record CreateFaenaRequest
{
    public Guid EmpresaId { get; init; }
    public string Name { get; init; } = null!;
    public string? Location { get; init; }
}
