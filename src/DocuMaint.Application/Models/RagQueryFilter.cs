namespace DocuMaint.Application.Models;

public class RagQueryFilter
{
    public Guid EmpresaId { get; init; }
    public Guid? FaenaId { get; init; }
    public Guid? EquipoId { get; init; }
    public Guid? ComponenteId { get; init; }
}
