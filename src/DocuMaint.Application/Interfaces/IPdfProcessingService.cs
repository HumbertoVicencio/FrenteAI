using DocuMaint.Application.Models;

namespace DocuMaint.Application.Interfaces;

public interface IPdfProcessingService
{
    Task<string> ExtraerTextoAsync(Stream pdfStream, CancellationToken ct = default);
    List<TextChunk> Fragmentar(string texto, int maxPalabras = 500, int solapamiento = 50);
}
