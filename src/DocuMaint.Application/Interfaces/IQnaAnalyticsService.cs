using DocuMaint.Application.DTOs.Qna;

namespace DocuMaint.Application.Interfaces;

public interface IQnaAnalyticsService
{
    Task RegistrarConsultaAsync(
        Guid empresaId,
        Guid? faenaId,
        Guid usuarioId,
        Guid? equipoId,
        Guid? componenteId,
        bool fueRespondida,
        IReadOnlyList<(Guid DocumentoId, string DocumentoTitulo)> documentosCitados,
        CancellationToken ct = default);

    Task<List<QnaQueryLogDto>> ObtenerConsultasAsync(Guid empresaId, Guid? faenaId, CancellationToken ct = default);
}
