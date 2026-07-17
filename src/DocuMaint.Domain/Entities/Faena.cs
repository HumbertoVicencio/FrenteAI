namespace DocuMaint.Domain.Entities;

public class Faena : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public string Nombre { get; private set; } = null!;
    public string? Ubicacion { get; private set; }

    public Empresa Empresa { get; private set; } = null!;
    public ICollection<Equipment> Equipos { get; private set; } = new List<Equipment>();
    public ICollection<Document> Documentos { get; private set; } = new List<Document>();

    private Faena() { }

    public Faena(Guid empresaId, string nombre, string? ubicacion, Guid usuarioCreadorId)
    {
        EmpresaId = empresaId;
        Nombre = nombre;
        Ubicacion = ubicacion;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public void Actualizar(string nombre, string? ubicacion, Guid usuarioModificadorId)
    {
        Nombre = nombre;
        Ubicacion = ubicacion;
        MarcarModificado(usuarioModificadorId);
    }
}
