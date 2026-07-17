namespace DocuMaint.Application.DTOs.Componente;

public class ComponentDto
{
    public Guid Id { get; init; }
    public Guid EquipoId { get; init; }
    public string EquipoCodigo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
    public string Codigo { get; init; } = null!;
    public string Nombre { get; init; } = null!;
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }
    public DateTime? FechaModificacion { get; init; }
    public int CantidadDocumentos { get; init; }
}
