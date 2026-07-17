using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize(Roles = "AdminDocumentos")]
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
    public async Task<ActionResult<List<EquipmentDto>>> GetAll(CancellationToken ct)
    {
        var equipos = await _taxonomy.GetEquiposAsync(ct);
        if (equipos.Count > 0)
            _logger.LogInformation("BACKEND GET Equipos: primero={Nombre}, desc={Desc}, activo={Activo}",
                equipos[0].Nombre, equipos[0].Descripcion, equipos[0].Activo);
        return Ok(equipos);
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<EquipmentDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetEquipoByIdAsync(id, ct));
    }

    [HttpPost]
    public async Task<ActionResult<EquipmentDto>> Create(CreateEquipmentRequest request, CancellationToken ct)
    {
        _logger.LogInformation("BACKEND POST Equipos: Claims del usuario:");
        foreach (var claim in HttpContext.User.Claims)
            _logger.LogInformation("  Claim: {Type} = {Value}", claim.Type, claim.Value);

        var result = await _taxonomy.CreateEquipoAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [HttpPut("{id:guid}")]
    public async Task<ActionResult<EquipmentDto>> Update(Guid id, UpdateEquipmentRequest request, CancellationToken ct)
    {
        return Ok(await _taxonomy.UpdateEquipoAsync(id, request, GetUsuarioId(), ct));
    }

    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _taxonomy.DeleteEquipoAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }
}
