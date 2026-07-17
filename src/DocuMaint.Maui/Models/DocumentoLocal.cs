using System.ComponentModel.DataAnnotations;
using System.ComponentModel.DataAnnotations.Schema;

namespace DocuMaint.Maui.Models;

public class DocumentoLocal
{
    [Key]
    [DatabaseGenerated(DatabaseGeneratedOption.None)]
    public Guid Id { get; set; }
    [DatabaseGenerated(DatabaseGeneratedOption.None)]
    public Guid VersionId { get; set; }
    public Guid CategoriaId { get; set; }
    public Guid EquipoId { get; set; }

    public string Titulo { get; set; } = null!;
    public string NombreArchivo { get; set; } = null!;
    public long TamanoBytes { get; set; }
    public int NumeroVersion { get; set; }
    public string RutaLocalEncriptada { get; set; } = null!;
    public bool PendienteDescarga { get; set; }

    public DateTime FechaSincronizacion { get; set; }
    public DateTime FechaAprobacion { get; set; }

    public CategoriaLocal? Categoria { get; set; }
    public EquipoLocal? Equipo { get; set; }
    public ICollection<DocumentoComponenteLocal> DocumentoComponentes { get; set; } = new List<DocumentoComponenteLocal>();
}
