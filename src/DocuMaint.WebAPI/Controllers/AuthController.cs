using System.Security.Claims;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Users;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[ApiController]
[Route("api/auth")]
public class AuthController : ControllerBase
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

        if (usuario.DebeCambiarPassword)
        {
            return StatusCode(403, new
            {
                code = "REQUIRE_PASSWORD_CHANGE",
                message = "Debe cambiar su contraseña antes de continuar.",
                usuarioId = usuario.Id,
                email = usuario.Email,
                empresaId = usuario.EmpresaId,
                rol = usuario.Rol.ToString()
            });
        }

        var roles = new List<string> { usuario.Rol.ToString() };
        roles.AddRange(usuario.Faenas.Select(f => f.Rol.ToString()));

        var faenasUnicas = usuario.Faenas
            .GroupBy(f => f.FaenaId)
            .Select(g => new
            {
                faenaId = g.Key,
                nombre = g.First().Faena?.Nombre ?? "Sin nombre",
                roles = g.Select(r => r.Rol.ToString()).Distinct().ToList()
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
                nombre = usuario.NombreCompleto,
                rol = usuario.Rol.ToString(),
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
        var usuarioId = Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)
            ?? throw new InvalidOperationException("Claim de usuario no encontrado."));
        await _userService.CambiarPasswordAsync(usuarioId, request.NuevaPassword);
        return Ok(new { message = "Contraseña actualizada. Inicie sesión nuevamente." });
    }

    [HttpPost("select-tenant")]
    [Authorize]
    public IActionResult SelectTenant([FromBody] SelectTenantRequestDto request)
    {
        var usuarioId = Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier) ?? throw new InvalidOperationException("Claim sub no encontrado"));
        var email = User.FindFirstValue(ClaimTypes.Email) ?? "";
        var empresaId = Guid.Parse(User.FindFirstValue("EmpresaId") ?? throw new InvalidOperationException("Claim EmpresaId no encontrado"));

        var roles = User.FindAll("role").Select(c => c.Value).ToList();

        var token = _tokenService.GenerarToken(
            usuarioId, email, roles, empresaId, request.FaenaId);

        return Ok(new { token });
    }

    [HttpPost("invitar")]
    [Authorize(Roles = "SysAdmin,AdminEmpresa")]
    public async Task<IActionResult> InvitarUsuario(
        [FromBody] InvitarUsuarioRequestDto request,
        CancellationToken ct)
    {
        var adminId = Guid.Parse(User.FindFirstValue(ClaimTypes.NameIdentifier)
            ?? throw new InvalidOperationException("Claim sub no encontrado."));
        var empresaId = Guid.Parse(User.FindFirstValue("EmpresaId")
            ?? throw new InvalidOperationException("Claim EmpresaId no encontrado."));

        var result = await _userService.InvitarUsuarioAsync(request, adminId, empresaId, ct);
        return Ok(result);
    }
}
