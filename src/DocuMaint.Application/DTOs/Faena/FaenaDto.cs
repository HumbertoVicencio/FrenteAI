namespace DocuMaint.Application.DTOs.Faena;

public class FaenaDto
{
    public Guid Id { get; init; }
    public Guid EmpresaId { get; init; }
    public string EmpresaNombre { get; init; } = null!;
    public string Nombre { get; init; } = null!;
    public string? Ubicacion { get; init; }
    public bool Activo { get; init; }
    public DateTime FechaCreacion { get; init; }
    public int CantidadEquipos { get; init; }
    public int CantidadDocumentos { get; init; }
}
