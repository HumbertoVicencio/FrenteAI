namespace DocuMaint.Maui.DTOs;

public enum SyncFase
{
    Conectando,
    RecibiendoCatalogo,
    LimpiandoObsoletos,
    Descargando,
    Completado,
    Error
}

public class SyncProgressInfo
{
    public SyncFase Fase { get; init; }
    public string Mensaje { get; init; } = null!;
    public int TotalDocumentos { get; init; }
    public int Procesados { get; init; }
    public int Fallidos { get; init; }
    public double Porcentaje => TotalDocumentos > 0
        ? (double)Procesados / TotalDocumentos
        : 0;
}
