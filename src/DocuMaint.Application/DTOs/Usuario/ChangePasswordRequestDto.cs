namespace DocuMaint.Application.DTOs.Usuario;

public record ChangePasswordRequestDto
{
    public string NewPassword { get; init; } = null!;
}
