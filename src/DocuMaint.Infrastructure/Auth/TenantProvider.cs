using System.Security.Claims;
using DocuMaint.Domain.Interfaces;
using Microsoft.AspNetCore.Http;

namespace DocuMaint.Infrastructure.Auth;

public class TenantProvider : ITenantProvider
{
    private readonly IHttpContextAccessor _httpContextAccessor;
    private Guid? _faenaOverride;

    public TenantProvider(IHttpContextAccessor httpContextAccessor)
    {
        _httpContextAccessor = httpContextAccessor;
    }

    public Guid EmpresaActualId
    {
        get
        {
            var claim = _httpContextAccessor.HttpContext?.User
                .FindFirstValue("EmpresaId");

            if (claim is not null)
                return Guid.Parse(claim);

            System.Diagnostics.Debug.WriteLine("TenantProvider: sin HttpContext, usando Guid.Empty");
            return Guid.Empty;
        }
    }

    public Guid? FaenaActualId
    {
        get => _faenaOverride
            ?? (Guid.TryParse(
                _httpContextAccessor.HttpContext?.User.FindFirstValue("FaenaId"),
                out var claimValue) ? claimValue : null);
        set => _faenaOverride = value;
    }

    public Guid UsuarioId
    {
        get
        {
            var claim = _httpContextAccessor.HttpContext?.User
                .FindFirstValue(ClaimTypes.NameIdentifier)
                ?? _httpContextAccessor.HttpContext?.User.FindFirstValue("sub")
                ?? throw new InvalidOperationException("Claim de usuario no encontrado.");

            return Guid.Parse(claim);
        }
    }
}
