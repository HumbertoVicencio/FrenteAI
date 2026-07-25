namespace DocuMaint.Application.DTOs.Usuario;

public record UsuarioAdminDto
{
    public Guid Id { get; init; }
    public string Email { get; init; } = null!;
    public string FullName { get; init; } = null!;
    public string CompanyRole { get; init; } = null!;
    public bool IsActive { get; init; }
    public DateTime CreatedAt { get; init; }
    public List<UsuarioSiteDto> Sites { get; init; } = new();
}
