namespace DocuMaint.Application.DTOs.Categoria;

public class UpdateCategoryRequest
{
    public string Nombre { get; init; } = null!;
    public string? Descripcion { get; init; }
}
