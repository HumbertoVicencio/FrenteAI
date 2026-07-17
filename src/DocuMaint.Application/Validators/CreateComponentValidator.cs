using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Componente;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class CreateComponentValidator : AbstractValidator<CreateComponentRequest>
{
    public CreateComponentValidator()
    {
        RuleFor(x => x.EquipoId)
            .NotEmpty().WithMessage("El equipo es obligatorio.");

        RuleFor(x => x.Codigo)
            .NotEmpty().WithMessage("El código es obligatorio.")
            .MinimumLength(ValidationConstants.Componente.CodigoMin)
            .MaximumLength(ValidationConstants.Componente.CodigoMax);

        RuleFor(x => x.Nombre)
            .NotEmpty().WithMessage("El nombre es obligatorio.")
            .MinimumLength(ValidationConstants.Componente.NombreMin)
            .MaximumLength(ValidationConstants.Componente.NombreMax);
    }
}
