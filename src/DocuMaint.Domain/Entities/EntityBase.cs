namespace DocuMaint.Domain.Entities;

public abstract class EntityBase
{
    public Guid Id { get; protected set; }
    public DateTime FechaCreacion { get; protected set; }
    public DateTime? FechaModificacion { get; protected set; }
    public Guid? UsuarioCreadorId { get; protected set; }
    public Guid? UsuarioModificadorId { get; protected set; }
    public bool Activo { get; protected set; }

    protected EntityBase()
    {
        Id = Guid.NewGuid();
        FechaCreacion = DateTime.UtcNow;
        Activo = true;
    }

    public void MarcarModificado(Guid usuarioModificadorId)
    {
        FechaModificacion = DateTime.UtcNow;
        UsuarioModificadorId = usuarioModificadorId;
    }

    public void MarcarInactivo(Guid usuarioModificadorId)
    {
        Activo = false;
        MarcarModificado(usuarioModificadorId);
    }

    public void MarcarActivo(Guid usuarioModificadorId)
    {
        Activo = true;
        MarcarModificado(usuarioModificadorId);
    }
}
