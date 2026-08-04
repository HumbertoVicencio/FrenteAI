using DocuMaint.Application.DTOs.Qna;
using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Entities;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Infrastructure.Services;

public class QnaAnalyticsService : IQnaAnalyticsService
{
    private readonly AppDbContext _db;

    public QnaAnalyticsService(AppDbContext db)
    {
        _db = db;
    }

    public async Task RegistrarConsultaAsync(
        Guid empresaId,
        Guid? faenaId,
        Guid usuarioId,
        Guid? equipoId,
        Guid? componenteId,
        bool fueRespondida,
        IReadOnlyList<(Guid DocumentoId, string DocumentoTitulo)> documentosCitados,
        CancellationToken ct = default)
    {
        var log = QnaQueryLog.Crear(empresaId, faenaId, usuarioId, equipoId, componenteId, fueRespondida);

        foreach (var (documentoId, documentoTitulo) in documentosCitados)
            log.AgregarDocumentoCitado(documentoId, documentoTitulo);

        _db.QnaQueryLogs.Add(log);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<List<QnaQueryLogDto>> ObtenerConsultasAsync(Guid empresaId, Guid? faenaId, CancellationToken ct = default)
    {
        var query = _db.QnaQueryLogs
            .Where(q => q.EmpresaId == empresaId);

        if (faenaId is not null)
            query = query.Where(q => q.FaenaId == faenaId);

        return await query
            .OrderByDescending(q => q.FechaCreacion)
            .Select(q => new QnaQueryLogDto
            {
                Id = q.Id,
                FechaConsulta = q.FechaCreacion,
                FueRespondida = q.FueRespondida,
                DocumentosCitados = q.DocumentosCitados
                    .Select(c => new DocumentoCitadoDto
                    {
                        DocumentoId = c.DocumentoId,
                        DocumentoTitulo = c.DocumentoTitulo
                    })
                    .ToList()
            })
            .ToListAsync(ct);
    }
}
