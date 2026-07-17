namespace DocuMaint.Domain.Entities;

public class Component : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public Guid EquipoId { get; private set; }
    public string Codigo { get; private set; } = null!;
    public string Nombre { get; private set; } = null!;

    public Empresa Empresa { get; private set; } = null!;
    public Equipment Equipo { get; private set; } = null!;
    public ICollection<DocumentComponent> DocumentoComponentes { get; private set; } = new List<DocumentComponent>();

    private Component() { }

    public Component(Guid equipoId, string codigo, string nombre, Guid empresaId, Guid usuarioCreadorId)
    {
        EquipoId = equipoId;
        EmpresaId = empresaId;
        Codigo = codigo;
        Nombre = nombre;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public void Actualizar(string codigo, string nombre, Guid usuarioModificadorId)
    {
        Codigo = codigo;
        Nombre = nombre;
        MarcarModificado(usuarioModificadorId);
    }
}
