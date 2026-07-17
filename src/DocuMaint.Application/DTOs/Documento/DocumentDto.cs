namespace DocuMaint.Application.DTOs.Documento;

public class DocumentDto
{
    public Guid Id { get; init; }
    public string Titulo { get; init; } = null!;
    public string NombreArchivo { get; init; } = null!;
    public long TamanoBytes { get; init; }
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }

    public Guid CategoriaId { get; init; }
    public string CategoriaNombre { get; init; } = null!;

    public Guid EquipoId { get; init; }
    public string EquipoCodigo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;

    public List<ComponenteResumenDto> Componentes { get; init; } = new();
    public DocumentVersionDto? VersionActiva { get; init; }
    public List<DocumentVersionDto> HistorialVersiones { get; set; } = new();
}
