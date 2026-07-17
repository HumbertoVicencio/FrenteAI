namespace DocuMaint.Application.DTOs.Componente;

public class CreateComponentRequest
{
    public Guid EquipoId { get; init; }
    public string Codigo { get; init; } = null!;
    public string Nombre { get; init; } = null!;
}
