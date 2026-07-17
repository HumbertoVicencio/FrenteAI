namespace DocuMaint.Application.DTOs.Categoria;

public class CategoryDto
{
    public Guid Id { get; init; }
    public string Nombre { get; init; } = null!;
    public string? Descripcion { get; init; }
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }
    public DateTime? FechaModificacion { get; init; }
    public int CantidadDocumentos { get; init; }
}
