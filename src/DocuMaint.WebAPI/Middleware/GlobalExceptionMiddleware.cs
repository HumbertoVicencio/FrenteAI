using System.Net;
using System.Text.Json;

namespace DocuMaint.WebAPI.Middleware;

/// <summary>
/// Middleware global que intercepta excepciones no manejadas y las convierte
/// en respuestas HTTP con el código de estado apropiado, evitando exponer
/// stack traces al cliente.
/// </summary>
public class GlobalExceptionMiddleware
{
    private readonly RequestDelegate _next;
    private readonly ILogger<GlobalExceptionMiddleware> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNamingPolicy = JsonNamingPolicy.CamelCase
    };

    public GlobalExceptionMiddleware(RequestDelegate next, ILogger<GlobalExceptionMiddleware> logger)
    {
        _next = next;
        _logger = logger;
    }

    public async Task InvokeAsync(HttpContext context)
    {
        try
        {
            await _next(context);
        }
        catch (Exception ex)
        {
            await HandleExceptionAsync(context, ex);
        }
    }

    private async Task HandleExceptionAsync(HttpContext context, Exception exception)
    {
        var (statusCode, errorCode, mensaje) = exception switch
        {
            KeyNotFoundException ex =>
                (HttpStatusCode.NotFound, "NOT_FOUND", ex.Message),

            ArgumentException ex =>
                (HttpStatusCode.BadRequest, "BAD_REQUEST", ex.Message),

            InvalidOperationException ex =>
                (HttpStatusCode.UnprocessableEntity, "INVALID_OPERATION", ex.Message),

            UnauthorizedAccessException ex =>
                (HttpStatusCode.Forbidden, "FORBIDDEN", ex.Message),

            OperationCanceledException =>
                (HttpStatusCode.ServiceUnavailable, "REQUEST_CANCELLED", "La operación fue cancelada."),

            _ =>
                (HttpStatusCode.InternalServerError, "INTERNAL_ERROR", "Ocurrió un error interno del servidor.")
        };

        if (statusCode == HttpStatusCode.InternalServerError)
            _logger.LogError(exception, "Error no manejado: {Message}", exception.Message);
        else
            _logger.LogWarning(exception, "[{StatusCode}] {ErrorCode}: {Message}",
                (int)statusCode, errorCode, mensaje);

        context.Response.ContentType = "application/json";
        context.Response.StatusCode = (int)statusCode;

        var response = new
        {
            error = new
            {
                code = errorCode,
                message = mensaje
            }
        };

        await context.Response.WriteAsync(
            JsonSerializer.Serialize(response, JsonOptions));
    }
}
