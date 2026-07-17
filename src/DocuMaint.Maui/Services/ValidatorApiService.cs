using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Interfaces;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Maui.Services;

public class ValidatorApiService
{
    private readonly HttpClient _httpClient;
    private readonly IAuthTokenProvider _authToken;
    private readonly ILogger<ValidatorApiService> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    public ValidatorApiService(HttpClient httpClient, IAuthTokenProvider authToken, ILogger<ValidatorApiService> logger)
    {
        _httpClient = httpClient;
        _authToken = authToken;
        _logger = logger;
    }

    private async Task SetAuthHeaderAsync()
    {
        var token = await _authToken.GetTokenAsync();
        _httpClient.DefaultRequestHeaders.Authorization =
            new AuthenticationHeaderValue("Bearer", token);
    }

    public async Task<List<PendingDocItemDto>> GetPendientesAsync(CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        return await _httpClient.GetFromJsonAsync<List<PendingDocItemDto>>(
            "/api/documentos/pendientes", JsonOptions, ct) ?? new();
    }

    public async Task AprobarAsync(Guid versionId, string? notas, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PostAsJsonAsync(
            $"/api/documentos/versiones/{versionId}/aprobar",
            new { notas }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        _logger.LogInformation("Versión aprobada: {VersionId}", versionId);
    }

    public async Task RechazarAsync(Guid versionId, string notas, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PostAsJsonAsync(
            $"/api/documentos/versiones/{versionId}/rechazar",
            new { notas }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        _logger.LogInformation("Versión rechazada: {VersionId}", versionId);
    }
}
