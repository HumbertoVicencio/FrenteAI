using DocuMaint.Domain.Enums;

namespace DocuMaint.Domain.Entities;

public class User : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public string Email { get; private set; } = null!;
    public string NombreCompleto { get; private set; } = null!;
    public string PasswordHash { get; private set; } = null!;
    public UserRole Rol { get; private set; }
    public bool DebeCambiarPassword { get; private set; }

    public Empresa Empresa { get; private set; } = null!;
    public ICollection<UsuarioFaena> Faenas { get; private set; } = new List<UsuarioFaena>();
    public ICollection<Document> DocumentosCreados { get; private set; } = new List<Document>();
    public ICollection<DocumentVersion> VersionesCreadas { get; private set; } = new List<DocumentVersion>();
    public ICollection<DocumentVersion> VersionesValidadas { get; private set; } = new List<DocumentVersion>();

    private User() { }

    public User(string email, string nombreCompleto, string passwordHash,
        UserRole rol, Guid empresaId, Guid usuarioCreadorId, bool debeCambiarPassword = false)
    {
        EmpresaId = empresaId;
        Email = email.ToLowerInvariant();
        NombreCompleto = nombreCompleto;
        PasswordHash = passwordHash;
        Rol = rol;
        UsuarioCreadorId = usuarioCreadorId;
        DebeCambiarPassword = debeCambiarPassword;
    }

    public void CambiarPassword(string nuevoPasswordHash)
    {
        PasswordHash = nuevoPasswordHash;
        DebeCambiarPassword = false;
    }

    public void AsignarFaena(Guid faenaId, UserRole rol, Guid asignadoPorUsuarioId)
    {
        var existente = Faenas.FirstOrDefault(f => f.FaenaId == faenaId && f.Rol == rol);
        if (existente is not null)
            return;

        Faenas.Add(new UsuarioFaena(Id, faenaId, rol, asignadoPorUsuarioId));
    }

    public void QuitarFaena(Guid faenaId, UserRole rol)
    {
        var existente = Faenas.FirstOrDefault(f => f.FaenaId == faenaId && f.Rol == rol);
        if (existente is not null)
            Faenas.Remove(existente);
    }

    public void CambiarRolEmpresa(UserRole nuevoRol, Guid usuarioModificadorId)
    {
        Rol = nuevoRol;
        MarcarModificado(usuarioModificadorId);
    }
}
