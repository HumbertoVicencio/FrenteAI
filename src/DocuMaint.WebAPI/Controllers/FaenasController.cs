using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize(Roles = "SysAdmin,AdminEmpresa")]
public class FaenasController : BaseController
{
    private readonly IAdminService _admin;

    public FaenasController(IAdminService admin)
    {
        _admin = admin;
    }

    [HttpGet]
    public async Task<ActionResult<List<FaenaDto>>> GetAll([FromQuery] Guid empresaId, CancellationToken ct)
    {
        return Ok(await _admin.GetFaenasAsync(empresaId, ct));
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<FaenaDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _admin.GetFaenaByIdAsync(id, ct));
    }

    [HttpPost]
    public async Task<ActionResult<FaenaDto>> Create(CreateFaenaRequest request, CancellationToken ct)
    {
        var result = await _admin.CreateFaenaAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [HttpPut("{id:guid}")]
    public async Task<ActionResult<FaenaDto>> Update(Guid id, UpdateFaenaRequest request, CancellationToken ct)
    {
        return Ok(await _admin.UpdateFaenaAsync(id, request, GetUsuarioId(), ct));
    }

    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _admin.DeleteFaenaAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }
}
