namespace DocuMaint.Application.DTOs.Categoria;

public record CreateCategoryRequest
{
    public string Name { get; init; } = null!;
    public string? Description { get; init; }
}
