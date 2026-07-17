namespace DocuMaint.Domain.Entities;

public class Equipment : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public Guid FaenaId { get; private set; }
    public string Codigo { get; private set; } = null!;
    public string Nombre { get; private set; } = null!;

    public Empresa Empresa { get; private set; } = null!;
    public Faena Faena { get; private set; } = null!;
    public ICollection<Component> Componentes { get; private set; } = new List<Component>();
    public ICollection<Document> Documentos { get; private set; } = new List<Document>();

    private Equipment() { }

    public Equipment(string codigo, string nombre, Guid empresaId, Guid faenaId, Guid usuarioCreadorId)
    {
        EmpresaId = empresaId;
        FaenaId = faenaId;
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
