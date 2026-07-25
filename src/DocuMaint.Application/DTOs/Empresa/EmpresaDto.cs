namespace DocuMaint.Application.DTOs.Empresa;

public record EmpresaDto
{
    public Guid Id { get; init; }
    public string Name { get; init; } = null!;
    public string Rut { get; init; } = null!;
    public bool IsActive { get; init; }
    public DateTime CreatedAt { get; init; }
    public int SiteCount { get; init; }
    public int UserCount { get; init; }
}
