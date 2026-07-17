namespace DocuMaint.Application.DTOs.Documento;

public class PendingDocumentDto
{
    public Guid DocumentoId { get; init; }
    public Guid VersionId { get; init; }
    public string Titulo { get; init; } = null!;
    public string NombreArchivo { get; init; } = null!;
    public long TamanoBytes { get; init; }
    public int NumeroVersion { get; init; }

    public string CategoriaNombre { get; init; } = null!;
    public string EquipoCodigo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
    public List<ComponenteResumenDto> Componentes { get; init; } = new();

    public string CreadoPor { get; init; } = null!;
    public DateTime FechaCreacion { get; init; }
}
