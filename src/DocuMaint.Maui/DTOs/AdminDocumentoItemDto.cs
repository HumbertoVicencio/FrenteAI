using System.Text.Json.Serialization;

namespace DocuMaint.Maui.DTOs;

public class AdminDocumentoItemDto
{
    [JsonPropertyName("id")]
    public Guid Id { get; init; }

    [JsonPropertyName("nombreArchivo")]
    public string NombreArchivo { get; init; } = null!;

    [JsonPropertyName("titulo")]
    public string Titulo { get; init; } = null!;

    [JsonPropertyName("equipoNombre")]
    public string EquipoNombre { get; init; } = null!;

    [JsonPropertyName("componenteNombres")]
    public string ComponenteNombres { get; init; } = null!;

    [JsonPropertyName("fechaSubida")]
    public DateTime FechaSubida { get; init; }

    [JsonPropertyName("estado")]
    public string Estado { get; init; } = null!;

    [JsonPropertyName("numeroVersion")]
    public int NumeroVersion { get; init; }

    [JsonPropertyName("versionId")]
    public Guid VersionId { get; init; }
}
