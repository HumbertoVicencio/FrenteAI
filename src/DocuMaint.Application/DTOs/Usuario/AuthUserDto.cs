namespace DocuMaint.Application.DTOs.Usuario;

public record AuthUserDto
{
    public Guid Id { get; init; }
    public string Email { get; init; } = null!;
    public string FullName { get; init; } = null!;
    public Guid EmpresaId { get; init; }
    public string Role { get; init; } = null!;
    public bool MustChangePassword { get; init; }
    public List<AuthUserFaenaDto> Sites { get; init; } = new();
}

public record AuthUserFaenaDto
{
    public Guid SiteId { get; init; }
    public string Name { get; init; } = null!;
    public string Role { get; init; } = null!;
}
