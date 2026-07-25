namespace DocuMaint.Application.DTOs.Usuario;

public record InvitarUsuarioResultDto
{
    public Guid UserId { get; init; }
    public string Email { get; init; } = null!;
    public bool EmailEnviado { get; init; }
}
