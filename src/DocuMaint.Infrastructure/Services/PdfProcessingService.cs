using System.Text.RegularExpressions;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Models;
using Microsoft.Extensions.Logging;
using UglyToad.PdfPig;
using UglyToad.PdfPig.Content;

namespace DocuMaint.Infrastructure.Services;

public class PdfProcessingService : IPdfProcessingService
{
    private readonly ILogger<PdfProcessingService> _logger;

    public PdfProcessingService(ILogger<PdfProcessingService> logger)
    {
        _logger = logger;
    }

    public async Task<string> ExtraerTextoAsync(Stream pdfStream, CancellationToken ct = default)
    {
        using var document = PdfDocument.Open(pdfStream);
        var paginas = document.GetPages().ToList();

        _logger.LogInformation("PDF abierto: {Paginas} páginas", paginas.Count);

        var textoCompleto = new List<string>();

        await Task.Run(() =>
        {
            foreach (var pagina in paginas)
            {
                ct.ThrowIfCancellationRequested();
                var textoPagina = pagina.Text?.Trim();
                if (!string.IsNullOrWhiteSpace(textoPagina))
                    textoCompleto.Add(textoPagina);
            }
        }, ct);

        return string.Join("\n\n", textoCompleto);
    }

    public List<TextChunk> Fragmentar(string texto, int maxPalabras = 1500, int solapamiento = 200)
    {
        if (string.IsNullOrWhiteSpace(texto))
            return new List<TextChunk>();

        var chunks = new List<TextChunk>();
        var palabras = Regex.Split(texto, @"\s+")
            .Where(w => !string.IsNullOrWhiteSpace(w))
            .ToList();

        if (palabras.Count == 0)
            return chunks;

        var indiceChunk = 0;
        var posicionInicio = 0;
        var ultimoInicioCaracter = 0;

        while (posicionInicio < palabras.Count)
        {
            var cantidad = Math.Min(maxPalabras, palabras.Count - posicionInicio);
            var chunkPalabras = palabras.GetRange(posicionInicio, cantidad);
            var textoChunk = string.Join(" ", chunkPalabras);

            var inicioCaracter = posicionInicio == 0
                ? 0
                : texto.IndexOf(chunkPalabras[0], ultimoInicioCaracter, StringComparison.Ordinal);

            if (inicioCaracter < 0) 
                inicioCaracter = ultimoInicioCaracter;

            chunks.Add(new TextChunk
            {
                Indice = indiceChunk++,
                Texto = textoChunk,
                InicioCaracter = inicioCaracter,
                FinCaracter = inicioCaracter + textoChunk.Length
            });

            ultimoInicioCaracter = inicioCaracter;

            var avance = maxPalabras - solapamiento;
            if (avance <= 0) avance = maxPalabras;

            posicionInicio += avance;
        }

        _logger.LogInformation(
            "Texto de {TotalPalabras} palabras fragmentado en {Chunks} chunks (max {MaxPalabras}, solape {Solapamiento})",
            palabras.Count, chunks.Count, maxPalabras, solapamiento);

        return chunks;
    }
}
