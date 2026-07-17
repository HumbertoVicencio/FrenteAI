using System.Text.Json.Serialization;

namespace DocuMaint.Maui.DTOs;

public class QaRequest
{
    [JsonPropertyName("pregunta")]
    public string Pregunta { get; init; } = null!;

    [JsonPropertyName("equipoId")]
    public Guid EquipoId { get; init; }

    [JsonPropertyName("componenteId")]
    public Guid? ComponenteId { get; init; }

    [JsonPropertyName("historial")]
    public List<MensajeHistorialDto>? Historial { get; init; }
}

public class MensajeHistorialDto
{
    [JsonPropertyName("rol")]
    public string Rol { get; init; } = null!;

    [JsonPropertyName("contenido")]
    public string Contenido { get; init; } = null!;
}

public class QaResponse
{
    [JsonPropertyName("respuesta")]
    public string Respuesta { get; init; } = null!;

    [JsonPropertyName("fuentes")]
    public List<QaFuente> Fuentes { get; init; } = new();
}

public class QaFuente
{
    [JsonPropertyName("documentoTitulo")]
    public string DocumentoTitulo { get; init; } = null!;

    [JsonPropertyName("equipoNombre")]
    public string EquipoNombre { get; init; } = null!;

    [JsonPropertyName("textoFragmento")]
    public string TextoFragmento { get; init; } = null!;
}
