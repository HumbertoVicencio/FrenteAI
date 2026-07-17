namespace DocuMaint.Application.Models;

public class VectorMetadata
{
    public Guid DocumentoId { get; init; }
    public Guid VersionId { get; init; }
    public Guid CategoriaId { get; init; }
    public Guid EquipoId { get; init; }
    public List<Guid> ComponentesIds { get; init; } = new();
    public Guid EmpresaId { get; init; }
    public Guid? FaenaId { get; init; }
    public bool EsCorporativo => FaenaId is null;
    public string VectorNamespaceId { get; init; } = null!;
    public int ChunkIndice { get; init; }
    public string DocumentoTitulo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
}
