namespace DocuMaint.Application.DTOs.Usuario;

public class LoginRequestDto
{
    public string Email { get; set; } = null!;
    public string Password { get; set; } = null!;
}
