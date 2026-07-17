namespace DocuMaint.Domain.Interfaces;

public interface ITenantProvider
{
    Guid EmpresaActualId { get; }
    Guid? FaenaActualId { get; set; }
    Guid UsuarioId { get; }
}
