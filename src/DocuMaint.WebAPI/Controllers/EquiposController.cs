using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize]
public class EquiposController : BaseController
{
    private readonly ITaxonomyService _taxonomy;
    private readonly ILogger<EquiposController> _logger;

    public EquiposController(ITaxonomyService taxonomy, ILogger<EquiposController> logger)
    {
        _taxonomy = taxonomy;
        _logger = logger;
    }

    [HttpGet]
    public async Task<ActionResult<List<EquipmentDto>>> GetAll([FromQuery] bool incluirInactivos, CancellationToken ct)
    {
        var equipos = await _taxonomy.GetEquiposAsync(incluirInactivos, ct);
        if (equipos.Count > 0)
            _logger.LogInformation("BACKEND GET Equipos: primero={Nombre}, activo={Activo}",
                equipos[0].Name, equipos[0].IsActive);
        return Ok(equipos);
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<EquipmentDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetEquipoByIdAsync(id, ct));
    }

    // Escritura: solo AdminDocumentos (mismo criterio que CategoriasController — antes
    // cualquier usuario autenticado podía crear/editar/deshabilitar equipos).
    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost]
    public async Task<ActionResult<EquipmentDto>> Create(CreateEquipmentRequest request, CancellationToken ct)
    {
        var result = await _taxonomy.CreateEquipoAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPut("{id:guid}")]
    public async Task<ActionResult<EquipmentDto>> Update(Guid id, UpdateEquipmentRequest request, CancellationToken ct)
    {
        return Ok(await _taxonomy.UpdateEquipoAsync(id, request, GetUsuarioId(), ct));
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _taxonomy.DeleteEquipoAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost("{id:guid}/activar")]
    public async Task<ActionResult<EquipmentDto>> Activate(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.ActivarEquipoAsync(id, GetUsuarioId(), ct));
    }
}
