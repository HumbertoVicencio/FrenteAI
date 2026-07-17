using DocuMaint.Domain.Enums;

namespace DocuMaint.Domain.Entities;

public class UsuarioFaena
{
    public Guid UsuarioId { get; private set; }
    public Guid FaenaId { get; private set; }
    public UserRole Rol { get; private set; }
    public DateTime FechaAsignacion { get; private set; }
    public Guid AsignadoPorUsuarioId { get; private set; }

    public User Usuario { get; private set; } = null!;
    public Faena Faena { get; private set; } = null!;

    private UsuarioFaena() { }

    public UsuarioFaena(Guid usuarioId, Guid faenaId, UserRole rol, Guid asignadoPorUsuarioId)
    {
        UsuarioId = usuarioId;
        FaenaId = faenaId;
        Rol = rol;
        AsignadoPorUsuarioId = asignadoPorUsuarioId;
        FechaAsignacion = DateTime.UtcNow;
    }
}
