namespace DocuMaint.Application.DTOs.Usuario;

public class InvitarUsuarioResultDto
{
    public Guid UsuarioId { get; init; }
    public string Email { get; init; } = null!;
    public bool EmailEnviado { get; init; }
}
