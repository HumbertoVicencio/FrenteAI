namespace DocuMaint.Application.DTOs.Documento;

public class AdminDocumentoDto
{
    public Guid Id { get; init; }
    public string NombreArchivo { get; init; } = null!;
    public string Titulo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
    public string ComponenteNombres { get; init; } = null!;
    public DateTime FechaSubida { get; init; }
    public string Estado { get; init; } = null!;
    public int NumeroVersion { get; init; }
    public Guid VersionId { get; init; }
}
