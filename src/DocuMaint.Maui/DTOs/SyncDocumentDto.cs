using System.Text.Json.Serialization;

namespace DocuMaint.Maui.DTOs;

public class SyncDocumentDto
{
    [JsonPropertyName("documentoId")]
    public Guid DocumentoId { get; init; }

    [JsonPropertyName("versionId")]
    public Guid VersionId { get; init; }

    [JsonPropertyName("titulo")]
    public string Titulo { get; init; } = null!;

    [JsonPropertyName("nombreArchivo")]
    public string NombreArchivo { get; init; } = null!;

    [JsonPropertyName("tamanoBytes")]
    public long TamanoBytes { get; init; }

    [JsonPropertyName("numeroVersion")]
    public int NumeroVersion { get; init; }

    [JsonPropertyName("fechaAprobacion")]
    public DateTime FechaAprobacion { get; init; }

    [JsonPropertyName("categoriaNombre")]
    public string CategoriaNombre { get; init; } = null!;

    [JsonPropertyName("categoriaId")]
    public Guid CategoriaId { get; init; }

    [JsonPropertyName("equipoCodigo")]
    public string EquipoCodigo { get; init; } = null!;

    [JsonPropertyName("equipoNombre")]
    public string EquipoNombre { get; init; } = null!;

    [JsonPropertyName("equipoId")]
    public Guid EquipoId { get; init; }

    [JsonPropertyName("componentes")]
    public List<SyncComponenteResumenDto> Componentes { get; init; } = new();

    [JsonPropertyName("rutaDescarga")]
    public string RutaDescarga { get; init; } = null!;
}

public class SyncComponenteResumenDto
{
    [JsonPropertyName("id")]
    public Guid Id { get; init; }

    [JsonPropertyName("codigo")]
    public string Codigo { get; init; } = null!;

    [JsonPropertyName("nombre")]
    public string Nombre { get; init; } = null!;
}
