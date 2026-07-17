using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Interfaces;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Maui.Services;

public class AiChatService
{
    private readonly HttpClient _httpClient;
    private readonly IAuthTokenProvider _authToken;
    private readonly ILogger<AiChatService> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    public AiChatService(
        HttpClient httpClient,
        IAuthTokenProvider authToken,
        ILogger<AiChatService> logger)
    {
        _httpClient = httpClient;
        _authToken = authToken;
        _logger = logger;
    }

    public async Task<QaResponse> PreguntarAsync(
        QaRequest request, CancellationToken ct = default)
    {
        var token = await _authToken.GetTokenAsync();
        _httpClient.DefaultRequestHeaders.Authorization =
            new AuthenticationHeaderValue("Bearer", token);

        _logger.LogInformation(
            "Enviando pregunta Q&A [Equipo={EquipoId}, Componente={ComponenteId}]",
            request.EquipoId, request.ComponenteId);

        var response = await _httpClient.PostAsJsonAsync(
            "/api/qna/ask", request, JsonOptions, ct);

        response.EnsureSuccessStatusCode();

        var rawJson = await response.Content.ReadAsStringAsync(ct);

        QaResponse qaResponse;
        try
        {
            qaResponse = JsonSerializer.Deserialize<QaResponse>(rawJson, JsonOptions)
                ?? throw new InvalidOperationException("Respuesta vacía del servidor.");
        }
        catch (JsonException jex)
        {
            _logger.LogError(jex, "Error deserializando respuesta Q&A. JSON: {Json}", rawJson);
            throw new InvalidOperationException(
                $"Error al procesar la respuesta del servidor: {jex.Message}", jex);
        }

        if (string.IsNullOrWhiteSpace(qaResponse.Respuesta))
        {
            _logger.LogWarning("API devolvió respuesta vacía. Fuentes: {Count}",
                qaResponse.Fuentes?.Count ?? 0);
        }

        _logger.LogInformation(
            "Respuesta recibida: {Longitud} caracteres, {Fuentes} fuentes",
            qaResponse.Respuesta?.Length ?? 0, qaResponse.Fuentes?.Count ?? 0);

        return qaResponse;
    }
}
