using DocuMaint.Domain.Interfaces;
using Microsoft.AspNetCore.Http;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;

namespace DocuMaint.WebAPI.Middleware;

public class TenantMiddleware
{
    private readonly RequestDelegate _next;
    private readonly ILogger<TenantMiddleware> _logger;

    public TenantMiddleware(RequestDelegate next, ILogger<TenantMiddleware> logger)
    {
        _next = next;
        _logger = logger;
    }

    public async Task InvokeAsync(HttpContext context)
    {
        var faenaHeader = context.Request.Headers["X-Faena-Id"].FirstOrDefault();

        if (!string.IsNullOrEmpty(faenaHeader) && Guid.TryParse(faenaHeader, out var faenaId))
        {
            var tenantProvider = context.RequestServices.GetRequiredService<ITenantProvider>();
            tenantProvider.FaenaActualId = faenaId;

            _logger.LogInformation("BACKEND: Header X-Faena-Id recibido = {FaenaId}", faenaId);
        }
        else
        {
            _logger.LogInformation("BACKEND: Header X-Faena-Id ausente o inválido. Usando JWT FaenaId.");
        }

        await _next(context);
    }
}
