namespace DocuMaint.Maui.Models;

public class DocumentoComponenteLocal
{
    public Guid DocumentoId { get; set; }
    public Guid ComponenteId { get; set; }

    public DocumentoLocal Documento { get; set; } = null!;
    public ComponenteLocal Componente { get; set; } = null!;
}
