using DocuMaint.Application.DTOs.Usuario;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class InvitarUsuarioValidator : AbstractValidator<InvitarUsuarioRequestDto>
{
    public InvitarUsuarioValidator()
    {
        RuleFor(x => x.Email)
            .NotEmpty().WithMessage("El email es obligatorio.")
            .EmailAddress().WithMessage("El formato del email no es válido.")
            .MaximumLength(ValidationConstants.Usuario.EmailMax);

        RuleFor(x => x.NombreCompleto)
            .NotEmpty().WithMessage("El nombre es obligatorio.")
            .MinimumLength(ValidationConstants.Usuario.NombreMin)
            .MaximumLength(ValidationConstants.Usuario.NombreMax);

        RuleFor(x => x.FaenaId)
            .NotEmpty().WithMessage("La faena es obligatoria.");

        RuleFor(x => x.Rol)
            .IsInEnum().WithMessage("El rol seleccionado no es válido.");
    }
}
