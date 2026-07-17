namespace DocuMaint.Application.DTOs.Categoria;

public class CreateCategoryRequest
{
    public string Nombre { get; init; } = null!;
    public string? Descripcion { get; init; }
}
