using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize(Roles = "SysAdmin")]
public class EmpresasController : BaseController
{
    private readonly IAdminService _admin;

    public EmpresasController(IAdminService admin)
    {
        _admin = admin;
    }

    [HttpGet]
    public async Task<ActionResult<List<EmpresaDto>>> GetAll(CancellationToken ct)
    {
        return Ok(await _admin.GetEmpresasAsync(ct));
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<EmpresaDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _admin.GetEmpresaByIdAsync(id, ct));
    }

    [HttpPost]
    public async Task<ActionResult<EmpresaDto>> Create(CreateEmpresaRequest request, CancellationToken ct)
    {
        var result = await _admin.CreateEmpresaAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [HttpPut("{id:guid}")]
    public async Task<ActionResult<EmpresaDto>> Update(Guid id, UpdateEmpresaRequest request, CancellationToken ct)
    {
        return Ok(await _admin.UpdateEmpresaAsync(id, request, GetUsuarioId(), ct));
    }

    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _admin.DeleteEmpresaAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }

    [HttpPost("{id:guid}/activar")]
    public async Task<ActionResult<EmpresaDto>> Activate(Guid id, CancellationToken ct)
    {
        return Ok(await _admin.ActivarEmpresaAsync(id, GetUsuarioId(), ct));
    }
}
