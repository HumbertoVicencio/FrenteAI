using DocuMaint.Infrastructure.Services;
using FluentAssertions;
using Microsoft.Extensions.Logging;
using Moq;

namespace DocuMaint.Tests.Infrastructure.Services;

public class PdfProcessingServiceTests
{
    private readonly Mock<ILogger<PdfProcessingService>> _loggerMock;
    private readonly PdfProcessingService _service;

    public PdfProcessingServiceTests()
    {
        _loggerMock = new Mock<ILogger<PdfProcessingService>>();
        _service = new PdfProcessingService(_loggerMock.Object);
    }

    [Fact]
    public void Fragmentar_ShouldReturnEmptyList_WhenTextIsNullOrWhiteSpace()
    {
        // Act
        var result = _service.Fragmentar("   ");

        // Assert
        result.Should().BeEmpty();
    }

    [Fact]
    public void Fragmentar_ShouldCreateChunks_WithCorrectOverlap()
    {
        // Arrange
        var text = string.Join(" ", Enumerable.Range(1, 100).Select(i => $"word{i}"));

        // Act
        var chunks = _service.Fragmentar(text, maxPalabras: 50, solapamiento: 10);

        // Assert
        chunks.Should().HaveCount(3); // 50, then 50-10=40 advance. 1st: 1..50. 2nd: 41..90. 3rd: 81..100
        
        chunks[0].Texto.Should().StartWith("word1 ");
        chunks[0].Texto.Should().EndWith(" word50");
        
        chunks[1].Texto.Should().StartWith("word41 ");
        chunks[1].Texto.Should().EndWith(" word90");
        
        chunks[2].Texto.Should().StartWith("word81 ");
        chunks[2].Texto.Should().EndWith(" word100");
    }

    [Fact]
    public void Fragmentar_ShouldCalculateCorrectCharacterIndices()
    {
        // Arrange
        var text = "Este es un texto de prueba para verificar los indices de los chunks creados.";
        // Words: Este(1) es(2) un(3) texto(4) de(5) prueba(6) para(7) verificar(8) los(9) indices(10) de(11) los(12) chunks(13) creados.(14)

        // Act
        var chunks = _service.Fragmentar(text, maxPalabras: 5, solapamiento: 2);

        // Assert
        chunks.Should().NotBeEmpty();

        foreach (var chunk in chunks)
        {
            var expectedText = text.Substring(chunk.InicioCaracter, chunk.FinCaracter - chunk.InicioCaracter);
            chunk.Texto.Should().Be(expectedText);
        }
    }
}
