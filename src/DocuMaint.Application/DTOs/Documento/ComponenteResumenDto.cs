namespace DocuMaint.Application.DTOs.Documento;

public class ComponenteResumenDto
{
    public Guid Id { get; init; }
    public string Codigo { get; init; } = null!;
    public string Nombre { get; init; } = null!;
}
