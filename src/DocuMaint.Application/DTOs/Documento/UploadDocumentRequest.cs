namespace DocuMaint.Application.DTOs.Documento;

public class UploadDocumentRequest
{
    public string Titulo { get; init; } = null!;
    public Guid CategoriaId { get; init; }
    public Guid EquipoId { get; init; }
    public List<Guid> ComponenteIds { get; init; } = new();
    public Guid? DocumentoId { get; init; }
}
