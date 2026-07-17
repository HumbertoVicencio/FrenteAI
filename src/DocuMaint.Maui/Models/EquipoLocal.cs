using System.ComponentModel.DataAnnotations;

namespace DocuMaint.Maui.Models;

public class EquipoLocal
{
    [Key]
    public Guid Id { get; set; }
    public string Codigo { get; set; } = null!;
    public string Nombre { get; set; } = null!;
}
