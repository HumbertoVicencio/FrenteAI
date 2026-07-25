namespace DocuMaint.Application.DTOs.Usuario;

public record UsuarioSiteDto
{
    public Guid FaenaId { get; init; }
    public string FaenaName { get; init; } = null!;
    public string Role { get; init; } = null!;
}
