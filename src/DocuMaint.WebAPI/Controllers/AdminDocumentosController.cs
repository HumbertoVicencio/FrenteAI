using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[ApiController]
[Route("api/admin/documentos")]
[Authorize(Roles = "AdminDocumentos")]
public class AdminDocumentosController : BaseController
{
    private readonly IDocumentService _documentService;

    public AdminDocumentosController(IDocumentService documentService)
    {
        _documentService = documentService;
    }

    [HttpGet]
    public async Task<IActionResult> Listar([FromQuery] int skip = 0, [FromQuery] int take = 50, CancellationToken ct = default)
    {
        var documentos = await _documentService.ObtenerTodosParaAdminAsync(skip, take, ct);
        return Ok(documentos);
    }

    [HttpGet("{id:guid}/historial")]
    public async Task<IActionResult> ObtenerHistorial(Guid id, CancellationToken ct)
    {
        var historial = await _documentService.ObtenerHistorialVersionesAsync(id, ct);
        return Ok(historial);
    }

    [HttpPost("{id:guid}/obsoletizar")]
    public async Task<IActionResult> MarcarObsoleto(Guid id, CancellationToken ct)
    {
        await _documentService.MarcarRagComoObsoletoAsync(id, GetUsuarioId(), ct);
        return Ok(new { mensaje = $"Documento {id} marcado como obsoleto en RAG." });
    }

    [HttpPost("{id:guid}/reactivar")]
    public async Task<IActionResult> Reactivar(Guid id, CancellationToken ct)
    {
        await _documentService.ReactivarRagAsync(id, GetUsuarioId(), ct);
        return Ok(new { mensaje = $"Documento {id} reactivado en RAG." });
    }

    // Acción de mantenimiento manual (ej. tras un cambio en la config de chunking del RAG):
    // reencola todos los documentos ya aprobados de la empresa para que se vuelvan a
    // fragmentar/indexar con la config vigente. Es asíncrono — devuelve cuántos se encolaron,
    // no espera a que terminen de procesarse (los va tomando DocumentIngestionWorker).
    [HttpPost("reindexar-todos")]
    public async Task<IActionResult> ReindexarTodos(CancellationToken ct)
    {
        var count = await _documentService.ReencolarTodosParaReindexacionAsync(ct);
        return Ok(new { mensaje = $"{count} documento(s) reencolado(s) para reindexación.", cantidad = count });
    }
}
