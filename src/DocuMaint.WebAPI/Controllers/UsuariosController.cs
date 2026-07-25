using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Enums;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize(Roles = "SysAdmin,AdminEmpresa")]
public class UsuariosController : BaseController
{
    private readonly IUserService _userService;

    public UsuariosController(IUserService userService)
    {
        _userService = userService;
    }

    [HttpGet]
    public async Task<ActionResult<List<UsuarioAdminDto>>> GetAll([FromQuery] Guid empresaId, CancellationToken ct)
    {
        // Mismo chequeo que FaenasController: un AdminEmpresa solo ve los usuarios de su
        // propia empresa; SysAdmin puede consultar cualquiera.
        if (!User.IsInRole("SysAdmin") && empresaId != GetEmpresaId())
            return Forbid();

        return Ok(await _userService.GetUsuariosByEmpresaAsync(empresaId, ct));
    }

    [HttpPost("{id:guid}/activar")]
    public async Task<ActionResult<UsuarioAdminDto>> Activate(Guid id, CancellationToken ct)
    {
        return Ok(await _userService.ActivarUsuarioAsync(id, GetUsuarioId(), GetEmpresaIdActor(), ct));
    }

    [HttpDelete("{id:guid}")]
    public async Task<ActionResult<UsuarioAdminDto>> Deactivate(Guid id, CancellationToken ct)
    {
        return Ok(await _userService.DesactivarUsuarioAsync(id, GetUsuarioId(), GetEmpresaIdActor(), ct));
    }

    [HttpPost("{id:guid}/faenas")]
    public async Task<ActionResult<UsuarioAdminDto>> AsignarFaena(Guid id, AsignarFaenaRequest request, CancellationToken ct)
    {
        return Ok(await _userService.AsignarFaenaAsync(id, request, GetUsuarioId(), GetEmpresaIdActor(), ct));
    }

    [HttpDelete("{id:guid}/faenas/{faenaId:guid}")]
    public async Task<ActionResult<UsuarioAdminDto>> QuitarFaena(Guid id, Guid faenaId, [FromQuery] UserRole rol, CancellationToken ct)
    {
        return Ok(await _userService.QuitarFaenaAsync(id, faenaId, rol, GetUsuarioId(), GetEmpresaIdActor(), ct));
    }

    [HttpPut("{id:guid}/rol")]
    public async Task<ActionResult<UsuarioAdminDto>> CambiarRolEmpresa(Guid id, CambiarRolEmpresaRequest request, CancellationToken ct)
    {
        return Ok(await _userService.CambiarRolEmpresaAsync(id, request, GetUsuarioId(), GetEmpresaIdActor(), ct));
    }

    // SysAdmin no tiene restricción de empresa (null); AdminEmpresa queda acotado a la suya.
    private Guid? GetEmpresaIdActor() => User.IsInRole("SysAdmin") ? null : GetEmpresaId();
}
