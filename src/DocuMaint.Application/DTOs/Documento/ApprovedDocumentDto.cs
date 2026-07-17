namespace DocuMaint.Application.DTOs.Documento;

public class ApprovedDocumentDto
{
    public Guid DocumentoId { get; init; }
    public Guid VersionId { get; init; }
    public string Titulo { get; init; } = null!;
    public string NombreArchivo { get; init; } = null!;
    public long TamanoBytes { get; init; }
    public int NumeroVersion { get; init; }
    public DateTime FechaAprobacion { get; init; }

    public string CategoriaNombre { get; init; } = null!;
    public Guid CategoriaId { get; init; }
    public string EquipoCodigo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
    public Guid EquipoId { get; init; }
    public List<ComponenteResumenDto> Componentes { get; init; } = new();

    public string RutaDescarga { get; init; } = null!;
}
