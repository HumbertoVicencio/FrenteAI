namespace DocuMaint.Application.DTOs.Faena;

public class CreateFaenaRequest
{
    public Guid EmpresaId { get; init; }
    public string Nombre { get; init; } = null!;
    public string? Ubicacion { get; init; }
}
