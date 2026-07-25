namespace DocuMaint.Application.DTOs.Faena;

public record UpdateFaenaRequest
{
    public string Name { get; init; } = null!;
    public string? Location { get; init; }
}
