using System.Text.Json;
using DocuMaint.Application.DTOs.Documento;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

public class DocumentosController : BaseController
{
    private readonly IDocumentService _documentService;
    private readonly IPdfStorageService _pdfStorage;

    public DocumentosController(IDocumentService documentService, IPdfStorageService pdfStorage)
    {
        _documentService = documentService;
        _pdfStorage = pdfStorage;
    }

    [HttpPost("upload")]
    [Authorize(Roles = "AdminDocumentos")]
    [RequestSizeLimit(50_000_000)]
    [ApiExplorerSettings(IgnoreApi = true)]
    public async Task<ActionResult<DocumentDto>> Upload(
        IFormFile pdfFile,
        [FromForm] string metadata,
        CancellationToken ct)
    {
        var request = JsonSerializer.Deserialize<UploadDocumentRequest>(metadata,
            new JsonSerializerOptions { PropertyNameCaseInsensitive = true })
            ?? throw new ArgumentException("Metadata inválido.");

        await using var stream = pdfFile.OpenReadStream();
        var result = await _documentService.UploadAsync(stream, pdfFile.FileName, request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [HttpGet("{id:guid}")]
    [Authorize]
    public async Task<ActionResult<DocumentDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _documentService.GetByIdAsync(id, ct));
    }

    [HttpGet]
    [Authorize]
    public async Task<ActionResult<List<ApprovedDocumentDto>>> GetDocumentos([FromQuery] string? query, CancellationToken ct)
    {
        return Ok(await _documentService.BuscarDocumentosAprobadosAsync(query, ct));
    }

    [HttpGet("pendientes")]
    [Authorize(Roles = "ValidadorDocumentos")]
    public async Task<ActionResult<List<PendingDocumentDto>>> GetPendientes(CancellationToken ct)
    {
        return Ok(await _documentService.GetPendientesAsync(ct));
    }

    [HttpPost("versiones/{versionId:guid}/aprobar")]
    [Authorize(Roles = "ValidadorDocumentos")]
    public async Task<ActionResult<DocumentVersionDto>> Aprobar(Guid versionId, ApproveRejectRequest request, CancellationToken ct)
    {
        return Ok(await _documentService.AprobarAsync(versionId, request, GetUsuarioId(), ct));
    }

    [HttpPost("versiones/{versionId:guid}/rechazar")]
    [Authorize(Roles = "ValidadorDocumentos")]
    public async Task<ActionResult<DocumentVersionDto>> Rechazar(Guid versionId, ApproveRejectRequest request, CancellationToken ct)
    {
        return Ok(await _documentService.RechazarAsync(versionId, request, GetUsuarioId(), ct));
    }

    [HttpGet("sincronizar")]
    [Authorize]
    public async Task<ActionResult<List<ApprovedDocumentDto>>> Sincronizar([FromQuery] DateTime? desde, CancellationToken ct)
    {
        return Ok(await _documentService.GetDocumentosParaSincronizarAsync(desde, ct));
    }

    [HttpGet("{versionId:guid}/descargar")]
    [Authorize]
    public async Task<IActionResult> Descargar(Guid versionId, CancellationToken ct)
    {
        var stream = await _documentService.GetPdfStreamAsync(versionId, ct);
        return File(stream, "application/pdf");
    }

    /// <summary>
    /// Descarga el PDF del documento original por su documentoId.
    /// Devuelve la última versión aprobada. Utilizado por el cliente Android
    /// cuando el LLM referencia un documento en la respuesta del chat.
    /// </summary>
    [HttpGet("{documentoId:guid}/pdf")]
    [Authorize]
    public async Task<IActionResult> DescargarPorDocumentoId(Guid documentoId, CancellationToken ct)
    {
        var stream = await _documentService.GetPdfStreamByDocumentoIdAsync(documentoId, ct);
        return File(stream, "application/pdf", $"{documentoId}.pdf");
    }
}
