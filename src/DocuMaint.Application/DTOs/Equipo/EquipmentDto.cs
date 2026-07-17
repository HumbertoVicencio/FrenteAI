namespace DocuMaint.Application.DTOs.Equipo;

public class EquipmentDto
{
    public Guid Id { get; init; }
    public string Codigo { get; init; } = null!;
    public string Nombre { get; init; } = null!;
    public string? Ubicacion { get; init; }
    public string? Descripcion { get; init; }
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }
    public DateTime? FechaModificacion { get; init; }
    public int CantidadComponentes { get; init; }
    public int CantidadDocumentos { get; init; }
}
