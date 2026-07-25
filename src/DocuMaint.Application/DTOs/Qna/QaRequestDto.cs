using DocuMaint.Application.Models;

namespace DocuMaint.Application.DTOs.Qna;

public record QaRequestDto
{
    public string Question { get; init; } = null!;
    public Guid? EquipmentId { get; init; }
    public Guid? ComponentId { get; init; }
    public List<MessageHistory>? History { get; init; }
}
