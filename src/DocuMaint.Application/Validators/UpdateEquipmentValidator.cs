using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Componente;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class UpdateEquipmentValidator : AbstractValidator<UpdateEquipmentRequest>
{
    public UpdateEquipmentValidator()
    {
        RuleFor(x => x.Codigo)
            .NotEmpty().WithMessage("El código es obligatorio.")
            .MinimumLength(ValidationConstants.Equipo.CodigoMin)
            .MaximumLength(ValidationConstants.Equipo.CodigoMax);

        RuleFor(x => x.Nombre)
            .NotEmpty().WithMessage("El nombre es obligatorio.")
            .MinimumLength(ValidationConstants.Equipo.NombreMin)
            .MaximumLength(ValidationConstants.Equipo.NombreMax);

        RuleFor(x => x.Ubicacion)
            .MaximumLength(ValidationConstants.Equipo.UbicacionMax)
            .When(x => x.Ubicacion is not null);
    }
}
