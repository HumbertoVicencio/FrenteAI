namespace DocuMaint.Application.DTOs.Documento;

public class DocumentVersionDto
{
    public Guid Id { get; init; }
    public int NumeroVersion { get; init; }
    public string Estado { get; init; } = null!;
    public string? NotasValidacion { get; init; }
    public DateTime FechaCreacion { get; init; }
    public string CreadoPor { get; init; } = null!;
    public DateTime? FechaValidacion { get; init; }
    public string? ValidadoPor { get; init; }
}
