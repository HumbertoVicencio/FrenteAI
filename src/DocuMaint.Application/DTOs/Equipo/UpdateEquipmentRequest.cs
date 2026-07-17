namespace DocuMaint.Application.DTOs.Equipo;

public class UpdateEquipmentRequest
{
    public string Codigo { get; init; } = null!;
    public string Nombre { get; init; } = null!;
    public string? Ubicacion { get; init; }
}
