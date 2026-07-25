using DocuMaint.Application.DTOs.Componente;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize]
public class ComponentesController : BaseController
{
    private readonly ITaxonomyService _taxonomy;

    public ComponentesController(ITaxonomyService taxonomy)
    {
        _taxonomy = taxonomy;
    }

    [HttpGet]
    public async Task<ActionResult<List<ComponentDto>>> GetAll([FromQuery] Guid? equipoId, [FromQuery] bool incluirInactivos, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetComponentesAsync(equipoId, incluirInactivos, ct));
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<ComponentDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetComponenteByIdAsync(id, ct));
    }

    // Escritura: solo AdminDocumentos (mismo criterio que CategoriasController — antes
    // cualquier usuario autenticado podía crear/editar/deshabilitar componentes).
    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost]
    public async Task<ActionResult<ComponentDto>> Create(CreateComponentRequest request, CancellationToken ct)
    {
        var result = await _taxonomy.CreateComponenteAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPut("{id:guid}")]
    public async Task<ActionResult<ComponentDto>> Update(Guid id, UpdateComponentRequest request, CancellationToken ct)
    {
        return Ok(await _taxonomy.UpdateComponenteAsync(id, request, GetUsuarioId(), ct));
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _taxonomy.DeleteComponenteAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost("{id:guid}/activar")]
    public async Task<ActionResult<ComponentDto>> Activate(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.ActivarComponenteAsync(id, GetUsuarioId(), ct));
    }
}
