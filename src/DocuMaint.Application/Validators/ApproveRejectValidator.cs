using DocuMaint.Application.DTOs.Documento;
using FluentValidation;

namespace DocuMaint.Application.Validators;

public class ApproveRejectValidator : AbstractValidator<ApproveRejectRequest>
{
    public ApproveRejectValidator()
    {
        RuleFor(x => x.Notas)
            .MaximumLength(ValidationConstants.Documento.NotasValidacionMax)
            .When(x => x.Notas is not null);
    }
}
