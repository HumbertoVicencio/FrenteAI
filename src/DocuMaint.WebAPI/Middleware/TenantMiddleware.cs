using DocuMaint.Domain.Interfaces;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;

namespace DocuMaint.WebAPI.Middleware;

public class TenantMiddleware
{
    private readonly RequestDelegate _next;

    public TenantMiddleware(RequestDelegate next)
    {
        _next = next;
    }

    public async Task InvokeAsync(HttpContext context)
    {
        var faenaHeader = context.Request.Headers["X-Faena-Id"].FirstOrDefault();

        if (!string.IsNullOrEmpty(faenaHeader) && Guid.TryParse(faenaHeader, out var faenaId))
        {
            var tenantProvider = context.RequestServices.GetRequiredService<ITenantProvider>();
            tenantProvider.FaenaActualId = faenaId;

            var logger = context.RequestServices.GetService<ILogger<TenantMiddleware>>();
            logger?.LogInformation("BACKEND: Header X-Faena-Id recibido = {FaenaId}", faenaId);
        }
        else
        {
            var logger = context.RequestServices.GetService<ILogger<TenantMiddleware>>();
            logger?.LogInformation("BACKEND: Header X-Faena-Id ausente o inválido. Usando JWT FaenaId.");
        }

        await _next(context);
    }
}
