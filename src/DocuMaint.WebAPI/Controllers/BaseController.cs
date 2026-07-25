using System.Security.Claims;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[ApiController]
[Route("api/[controller]")]
public abstract class BaseController : ControllerBase
{
    protected Guid GetUsuarioId()
    {
        var claim = User.FindFirstValue(ClaimTypes.NameIdentifier)
                 ?? User.FindFirstValue("sub")
                 ?? throw new InvalidOperationException("Claim de usuario no encontrado en el token.");
        return Guid.Parse(claim);
    }

    protected Guid GetEmpresaId()
    {
        var claim = User.FindFirstValue("EmpresaId")
                 ?? throw new InvalidOperationException("Claim EmpresaId no encontrado en el token.");
        return Guid.Parse(claim);
    }
}
