namespace DocuMaint.Application.DTOs.Categoria;

public record UpdateCategoryRequest
{
    public string Name { get; init; } = null!;
    public string? Description { get; init; }
}
