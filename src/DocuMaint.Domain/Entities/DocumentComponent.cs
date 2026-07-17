namespace DocuMaint.Domain.Entities;

public class DocumentComponent
{
    public Guid DocumentoId { get; private set; }
    public Guid ComponenteId { get; private set; }
    public DateTime FechaAsociacion { get; private set; }
    public Guid UsuarioAsociadorId { get; private set; }

    public Document Documento { get; private set; } = null!;
    public Component Componente { get; private set; } = null!;

    private DocumentComponent() { }

    public DocumentComponent(Guid documentoId, Guid componenteId, Guid usuarioAsociadorId)
    {
        DocumentoId = documentoId;
        ComponenteId = componenteId;
        UsuarioAsociadorId = usuarioAsociadorId;
        FechaAsociacion = DateTime.UtcNow;
    }
}
