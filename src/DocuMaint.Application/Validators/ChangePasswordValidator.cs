using DocuMaint.Application.DTOs.Usuario;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class ChangePasswordValidator : AbstractValidator<ChangePasswordRequestDto>
{
    public ChangePasswordValidator()
    {
        RuleFor(x => x.NuevaPassword)
            .NotEmpty().WithMessage("La nueva contraseña es obligatoria.")
            .MinimumLength(ValidationConstants.Usuario.PasswordMin)
            .MaximumLength(ValidationConstants.Usuario.PasswordMax);
    }
}
