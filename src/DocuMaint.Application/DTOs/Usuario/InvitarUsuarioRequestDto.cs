using DocuMaint.Domain.Enums;

namespace DocuMaint.Application.DTOs.Usuario;

public class InvitarUsuarioRequestDto
{
    public string Email { get; init; } = null!;
    public string NombreCompleto { get; init; } = null!;
    public Guid FaenaId { get; init; }
    public UserRole Rol { get; init; }
}
