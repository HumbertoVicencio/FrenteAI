namespace DocuMaint.Application.DTOs.Equipo;

public record UpdateEquipmentRequest
{
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
    public string? Location { get; init; }
}
