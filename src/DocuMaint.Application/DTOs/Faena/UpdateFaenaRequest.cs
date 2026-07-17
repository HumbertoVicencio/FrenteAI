namespace DocuMaint.Application.DTOs.Faena;

public class UpdateFaenaRequest
{
    public string Nombre { get; init; } = null!;
    public string? Ubicacion { get; init; }
}
