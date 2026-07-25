using DocuMaint.Application.DTOs.Usuario;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class AsignarFaenaValidator : AbstractValidator<AsignarFaenaRequest>
{
    public AsignarFaenaValidator()
    {
        RuleFor(x => x.FaenaId)
            .NotEmpty().WithMessage("La faena es obligatoria.");

        RuleFor(x => x.Role)
            .IsInEnum().WithMessage("El rol seleccionado no es válido.");
    }
}
