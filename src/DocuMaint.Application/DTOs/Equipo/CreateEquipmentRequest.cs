namespace DocuMaint.Application.DTOs.Equipo;

public record CreateEquipmentRequest
{
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
    public string? Location { get; init; }
}
