namespace DocuMaint.Application.DTOs.Empresa;

public class EmpresaDto
{
    public Guid Id { get; init; }
    public string Nombre { get; init; } = null!;
    public string Rut { get; init; } = null!;
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }
    public int CantidadFaenas { get; init; }
    public int CantidadUsuarios { get; init; }
}
