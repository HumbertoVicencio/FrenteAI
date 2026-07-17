namespace DocuMaint.Domain.Entities;

public class Category : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public string Nombre { get; private set; } = null!;
    public string? Descripcion { get; private set; }

    public Empresa Empresa { get; private set; } = null!;
    public ICollection<Document> Documentos { get; private set; } = new List<Document>();

    private Category() { }

    public Category(string nombre, string? descripcion, Guid empresaId, Guid usuarioCreadorId)
    {
        EmpresaId = empresaId;
        Nombre = nombre;
        Descripcion = descripcion;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public void Actualizar(string nombre, string? descripcion, Guid usuarioModificadorId)
    {
        Nombre = nombre;
        Descripcion = descripcion;
        MarcarModificado(usuarioModificadorId);
    }
}
