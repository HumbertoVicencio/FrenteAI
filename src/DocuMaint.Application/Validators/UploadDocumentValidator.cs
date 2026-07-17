using DocuMaint.Application.DTOs.Documento;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class UploadDocumentValidator : AbstractValidator<UploadDocumentRequest>
{
    public UploadDocumentValidator()
    {
        RuleFor(x => x.Titulo)
            .NotEmpty().WithMessage("El título es obligatorio.")
            .MinimumLength(ValidationConstants.Documento.TituloMin)
            .MaximumLength(ValidationConstants.Documento.TituloMax);

        When(x => x.DocumentoId is null, () =>
        {
            RuleFor(x => x.CategoriaId)
                .NotEmpty().WithMessage("La categoría es obligatoria.");

            RuleFor(x => x.EquipoId)
                .NotEmpty().WithMessage("El equipo es obligatorio.");

            RuleFor(x => x.ComponenteIds)
                .NotEmpty().WithMessage("Debe seleccionar al menos un componente.");
        });
    }
}
