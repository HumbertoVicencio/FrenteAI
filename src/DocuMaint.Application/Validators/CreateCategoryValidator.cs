using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Componente;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class CreateCategoryValidator : AbstractValidator<CreateCategoryRequest>
{
    public CreateCategoryValidator()
    {
        RuleFor(x => x.Name)
            .NotEmpty().WithMessage("El nombre es obligatorio.")
            .MinimumLength(ValidationConstants.Categoria.NombreMin)
            .MaximumLength(ValidationConstants.Categoria.NombreMax);

        RuleFor(x => x.Description)
            .MaximumLength(ValidationConstants.Categoria.DescripcionMax)
            .When(x => x.Description is not null);
    }
}
