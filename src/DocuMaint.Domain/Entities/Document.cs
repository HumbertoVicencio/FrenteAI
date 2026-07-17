namespace DocuMaint.Domain.Entities;

public class Document : EntityBase
{
    public Guid EmpresaId { get; private set; }
    public Guid? FaenaId { get; private set; }
    public Guid CategoriaId { get; private set; }
    public Guid EquipoId { get; private set; }
    public string Titulo { get; private set; } = null!;
    public string NombreArchivo { get; private set; } = null!;
    public string ContentType { get; private set; } = "application/pdf";
    public long TamanoBytes { get; private set; }
    public bool PermiteDescargaOffline { get; private set; } = true;

    public Empresa Empresa { get; private set; } = null!;
    public Faena? Faena { get; private set; }
    public User UsuarioCreador { get; private set; } = null!;
    public Category Categoria { get; private set; } = null!;
    public Equipment Equipo { get; private set; } = null!;

    public ICollection<DocumentComponent> DocumentoComponentes { get; private set; } = new List<DocumentComponent>();
    public ICollection<DocumentVersion> Versiones { get; private set; } = new List<DocumentVersion>();

    private Document() { }

    public Document(
        Guid empresaId,
        Guid? faenaId,
        Guid categoriaId,
        Guid equipoId,
        string titulo,
        string nombreArchivo,
        long tamanoBytes,
        Guid usuarioCreadorId,
        bool permiteDescargaOffline = true)
    {
        EmpresaId = empresaId;
        FaenaId = faenaId;
        CategoriaId = categoriaId;
        EquipoId = equipoId;
        Titulo = titulo;
        NombreArchivo = nombreArchivo;
        TamanoBytes = tamanoBytes;
        PermiteDescargaOffline = permiteDescargaOffline;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public DocumentVersion VersionActiva()
    {
        return Versiones
            .Where(v => v.Estado == Enums.VersionStatus.Approved)
            .MaxBy(v => v.NumeroVersion)!;
    }

    public DocumentVersion? ObtenerVersionActiva()
    {
        return Versiones
            .Where(v => v.Estado == Enums.VersionStatus.Approved)
            .MaxBy(v => v.NumeroVersion);
    }
}
