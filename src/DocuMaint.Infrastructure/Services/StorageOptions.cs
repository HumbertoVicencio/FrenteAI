namespace DocuMaint.Infrastructure.Services;

public class StorageOptions
{
    public const string SectionName = "Storage";

    /// <summary>
    /// Carpeta base donde se guardan los PDFs subidos. Si no se configura, se usa
    /// "uploads" relativo al directorio de trabajo actual (comportamiento de desarrollo local).
    /// </summary>
    public string? BasePath { get; set; }
}
