using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Componente;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class UpdateEquipmentValidator : AbstractValidator<UpdateEquipmentRequest>
{
    public UpdateEquipmentValidator()
    {
        RuleFor(x => x.Code)
            .NotEmpty().WithMessage("El código es obligatorio.")
            .MinimumLength(ValidationConstants.Equipo.CodigoMin)
            .MaximumLength(ValidationConstants.Equipo.CodigoMax);

        RuleFor(x => x.Name)
            .NotEmpty().WithMessage("El nombre es obligatorio.")
            .MinimumLength(ValidationConstants.Equipo.NombreMin)
            .MaximumLength(ValidationConstants.Equipo.NombreMax);

        RuleFor(x => x.Location)
            .MaximumLength(ValidationConstants.Equipo.UbicacionMax)
            .When(x => x.Location is not null);
    }
}
