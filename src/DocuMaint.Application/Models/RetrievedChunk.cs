namespace DocuMaint.Application.Models;

public class RetrievedChunk
{
    public string VectorId { get; init; } = null!;
    public string Texto { get; init; } = null!;
    public float Score { get; init; }
    public string DocumentoTitulo { get; init; } = null!;
    public Guid DocumentoId { get; init; }
    public string EquipoNombre { get; init; } = null!;
    public bool EsCorporativo { get; init; }
}
