using System.Text.Json.Serialization;

namespace DocuMaint.Maui.DTOs;

public record class TaxonomyItemDto
{
    [JsonPropertyName("id")]
    public Guid Id { get; init; }

    [JsonPropertyName("nombre")]
    public string Nombre { get; init; } = null!;

    [JsonPropertyName("descripcion")]
    public string? Descripcion { get; init; }

    [JsonPropertyName("codigo")]
    public string? Codigo { get; init; }

    [JsonPropertyName("ubicacion")]
    public string? Ubicacion { get; init; }

    [JsonPropertyName("equipoId")]
    public Guid? EquipoId { get; init; }

    [JsonPropertyName("equipoCodigo")]
    public string? EquipoCodigo { get; init; }

    [JsonPropertyName("equipoNombre")]
    public string? EquipoNombre { get; init; }

    [JsonPropertyName("activo")]
    public bool Activo { get; init; }

    [JsonPropertyName("cantidadDocumentos")]
    public int CantidadDocumentos { get; init; }

    [JsonPropertyName("cantidadComponentes")]
    public int CantidadComponentes { get; init; }
}

public class PendingDocItemDto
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

    [JsonPropertyName("categoriaNombre")]
    public string CategoriaNombre { get; init; } = null!;

    [JsonPropertyName("equipoCodigo")]
    public string EquipoCodigo { get; init; } = null!;

    [JsonPropertyName("equipoNombre")]
    public string EquipoNombre { get; init; } = null!;

    [JsonPropertyName("componentes")]
    public List<PendingComponenteDto> Componentes { get; init; } = new();

    [JsonPropertyName("creadoPor")]
    public string CreadoPor { get; init; } = null!;

    [JsonPropertyName("fechaCreacion")]
    public DateTime FechaCreacion { get; init; }
}

public class PendingComponenteDto
{
    [JsonPropertyName("id")]
    public Guid Id { get; init; }

    [JsonPropertyName("codigo")]
    public string Codigo { get; init; } = null!;

    [JsonPropertyName("nombre")]
    public string Nombre { get; init; } = null!;
}
