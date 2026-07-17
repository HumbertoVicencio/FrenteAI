using System.ComponentModel.DataAnnotations;

namespace DocuMaint.Maui.Models;

public class ComponenteLocal
{
    [Key]
    public Guid Id { get; set; }
    public Guid EquipoId { get; set; }
    public string Codigo { get; set; } = null!;
    public string Nombre { get; set; } = null!;

    public EquipoLocal Equipo { get; set; } = null!;
}
