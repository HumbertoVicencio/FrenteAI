using DocuMaint.Application.DTOs.Usuario;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class CambiarRolEmpresaValidator : AbstractValidator<CambiarRolEmpresaRequest>
{
    public CambiarRolEmpresaValidator()
    {
        RuleFor(x => x.Role)
            .IsInEnum().WithMessage("El rol seleccionado no es válido.");
    }
}
