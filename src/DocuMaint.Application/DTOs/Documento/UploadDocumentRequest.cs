namespace DocuMaint.Application.DTOs.Documento;

public record UploadDocumentRequest
{
    public string Title { get; init; } = null!;
    public Guid CategoryId { get; init; }
    public Guid EquipmentId { get; init; }
    public List<Guid> ComponentIds { get; init; } = new();
    public Guid? DocumentoId { get; init; }
}
