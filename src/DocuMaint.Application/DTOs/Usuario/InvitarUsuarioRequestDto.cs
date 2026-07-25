using DocuMaint.Domain.Enums;

namespace DocuMaint.Application.DTOs.Usuario;

public record InvitarUsuarioRequestDto
{
    public string Email { get; init; } = null!;
    public string FullName { get; init; } = null!;
    public Guid SiteId { get; init; }
    public UserRole Role { get; init; }
}
