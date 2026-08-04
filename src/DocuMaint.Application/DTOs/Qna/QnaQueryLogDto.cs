namespace DocuMaint.Application.DTOs.Qna;

public record QnaQueryLogDto
{
    public Guid Id { get; init; }
    public DateTime FechaConsulta { get; init; }
    public bool FueRespondida { get; init; }
    public List<DocumentoCitadoDto> DocumentosCitados { get; init; } = new();
}

public record DocumentoCitadoDto
{
    public Guid DocumentoId { get; init; }
    public string DocumentoTitulo { get; init; } = null!;
}
