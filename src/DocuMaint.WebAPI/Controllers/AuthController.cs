using System.Security.Claims;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Application.Interfaces;

using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[ApiController]
[Route("api/auth")]
public class AuthController : BaseController
{
    private readonly ITokenService _tokenService;
    private readonly IUserService _userService;

    public AuthController(ITokenService tokenService, IUserService userService)
    {
        _tokenService = tokenService;
        _userService = userService;
    }

    [HttpPost("login")]
    public async Task<IActionResult> Login([FromBody] LoginRequestDto request)
    {
        var usuario = await _userService.GetByEmailAsync(request.Email);

        if (usuario is null)
            return Unauthorized(new { error = "Credenciales inválidas." });

        var passwordValida = await _userService.ValidarCredencialesAsync(request.Email, request.Password);
        if (!passwordValida)
            return Unauthorized(new { error = "Credenciales inválidas." });

        if (usuario.MustChangePassword)
        {
            return StatusCode(403, new
            {
                code = "REQUIRE_PASSWORD_CHANGE",
                message = "Debe cambiar su contraseña antes de continuar.",
                usuarioId = usuario.Id,
                email = usuario.Email,
                empresaId = usuario.EmpresaId,
                rol = usuario.Role
            });
        }

        var roles = new List<string> { usuario.Role };
        roles.AddRange(usuario.Sites.Select(f => f.Role));

        var faenasUnicas = usuario.Sites
            .GroupBy(f => f.SiteId)
            .Select(g => new
            {
                faenaId = g.Key,
                nombre = g.First().Name,
                roles = g.Select(r => r.Role).Distinct().ToList()
            })
            .ToList();

        Guid? faenaIdAutomatica = faenasUnicas.Count == 1
            ? faenasUnicas[0].faenaId
            : null;

        var token = _tokenService.GenerarToken(
            usuario.Id, usuario.Email, roles, usuario.EmpresaId, faenaIdAutomatica);

        return Ok(new
        {
            token,
            usuario = new
            {
                id = usuario.Id,
                email = usuario.Email,
                nombre = usuario.FullName,
                rol = usuario.Role,
                empresaId = usuario.EmpresaId,
                faenas = faenasUnicas.Select(f => new
                {
                    faenaId = f.faenaId,
                    nombre = f.nombre,
                    rol = string.Join(", ", f.roles)
                })
            }
        });
    }

    [HttpPost("change-password")]
    [Authorize]
    public async Task<IActionResult> ChangePassword([FromBody] ChangePasswordRequestDto request, CancellationToken ct)
    {
        var usuarioId = GetUsuarioId();
        await _userService.CambiarPasswordAsync(usuarioId, request.NewPassword);
        return Ok(new { message = "Contraseña actualizada. Inicie sesión nuevamente." });
    }

    [HttpGet("mis-faenas")]
    [Authorize]
    public async Task<IActionResult> MisFaenas(CancellationToken ct)
    {
        var faenas = await _userService.ObtenerFaenasAsignadasAsync(GetUsuarioId(), ct);
        return Ok(faenas);
    }

    [HttpPost("select-tenant")]
    [Authorize]
    public async Task<IActionResult> SelectTenant([FromBody] SelectTenantRequestDto request, CancellationToken ct)
    {
        var usuarioId = GetUsuarioId();

        // Antes no se validaba que el SiteId recibido fuera realmente una faena asignada al
        // usuario — cualquier GUID pasaba y quedaba embebido en el token reemitido.
        var faenasAsignadas = await _userService.ObtenerFaenasAsignadasAsync(usuarioId, ct);
        if (!faenasAsignadas.Any(f => f.Id == request.SiteId))
            return Forbid();

        var email = User.FindFirstValue(ClaimTypes.Email) ?? "";
        var empresaId = Guid.Parse(User.FindFirstValue("EmpresaId") ?? throw new InvalidOperationException("Claim EmpresaId no encontrado"));

        var roles = User.FindAll("role").Select(c => c.Value).ToList();

        var token = _tokenService.GenerarToken(
            usuarioId, email, roles, empresaId, request.SiteId);

        return Ok(new { token });
    }

    [HttpPost("invitar")]
    [Authorize(Roles = "SysAdmin,AdminEmpresa")]
    public async Task<IActionResult> InvitarUsuario(
        [FromBody] InvitarUsuarioRequestDto request,
        CancellationToken ct)
    {
        var adminId = GetUsuarioId();

        // SysAdmin puede invitar a cualquier faena de cualquier empresa (sin restricción);
        // AdminEmpresa solo dentro de la suya propia.
        Guid? empresaIdActor = User.IsInRole("SysAdmin")
            ? null
            : Guid.Parse(User.FindFirstValue("EmpresaId")
                ?? throw new InvalidOperationException("Claim EmpresaId no encontrado."));

        var result = await _userService.InvitarUsuarioAsync(request, adminId, empresaIdActor, ct);
        return Ok(result);
    }
}
