namespace DocuMaint.Application.Models;

public class TextChunk
{
    public int Indice { get; init; }
    public string Texto { get; init; } = null!;
    public int InicioCaracter { get; init; }
    public int FinCaracter { get; init; }
}
