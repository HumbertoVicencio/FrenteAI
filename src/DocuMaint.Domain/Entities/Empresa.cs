namespace DocuMaint.Domain.Entities;

public class Empresa : EntityBase
{
    public string Nombre { get; private set; } = null!;
    public string Rut { get; private set; } = null!;

    public ICollection<Faena> Faenas { get; private set; } = new List<Faena>();
    public ICollection<User> Usuarios { get; private set; } = new List<User>();

    private Empresa() { }

    public Empresa(string nombre, string rut, Guid usuarioCreadorId)
    {
        Nombre = nombre;
        Rut = rut;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public void Actualizar(string nombre, string rut, Guid usuarioModificadorId)
    {
        Nombre = nombre;
        Rut = rut;
        MarcarModificado(usuarioModificadorId);
    }
}
