using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Interfaces;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Maui.Services;

public class AdminApiService
{
    private readonly HttpClient _httpClient;
    private readonly IAuthTokenProvider _authToken;
    private readonly ILogger<AdminApiService> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    public AdminApiService(HttpClient httpClient, IAuthTokenProvider authToken, ILogger<AdminApiService> logger)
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

    public async Task<List<TaxonomyItemDto>> GetCategoriasAsync(CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        return await _httpClient.GetFromJsonAsync<List<TaxonomyItemDto>>(
            "/api/categorias", JsonOptions, ct) ?? new();
    }

    public async Task<TaxonomyItemDto> CreateCategoriaAsync(string nombre, string? descripcion, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PostAsJsonAsync("/api/categorias",
            new { nombre, descripcion }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        return (await response.Content.ReadFromJsonAsync<TaxonomyItemDto>(JsonOptions, ct))!;
    }

    public async Task UpdateCategoriaAsync(Guid id, string nombre, string? descripcion, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PutAsJsonAsync($"/api/categorias/{id}",
            new { nombre, descripcion }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task DeleteCategoriaAsync(Guid id, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.DeleteAsync($"/api/categorias/{id}", ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task<List<TaxonomyItemDto>> GetEquiposAsync(CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        return await _httpClient.GetFromJsonAsync<List<TaxonomyItemDto>>(
            "/api/equipos", JsonOptions, ct) ?? new();
    }

    public async Task<TaxonomyItemDto> CreateEquipoAsync(string codigo, string nombre, string? ubicacion, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PostAsJsonAsync("/api/equipos",
            new { codigo, nombre, ubicacion }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        return (await response.Content.ReadFromJsonAsync<TaxonomyItemDto>(JsonOptions, ct))!;
    }

    public async Task UpdateEquipoAsync(Guid id, string codigo, string nombre, string? ubicacion, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PutAsJsonAsync($"/api/equipos/{id}",
            new { codigo, nombre, ubicacion }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task DeleteEquipoAsync(Guid id, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.DeleteAsync($"/api/equipos/{id}", ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task<List<TaxonomyItemDto>> GetComponentesAsync(Guid? equipoId = null, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var url = "/api/componentes";
        if (equipoId.HasValue)
            url += $"?equipoId={equipoId.Value}";
        return await _httpClient.GetFromJsonAsync<List<TaxonomyItemDto>>(url, JsonOptions, ct) ?? new();
    }

    public async Task<TaxonomyItemDto> CreateComponenteAsync(Guid equipoId, string codigo, string nombre, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PostAsJsonAsync("/api/componentes",
            new { equipoId, codigo, nombre }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        return (await response.Content.ReadFromJsonAsync<TaxonomyItemDto>(JsonOptions, ct))!;
    }

    public async Task UpdateComponenteAsync(Guid id, string codigo, string nombre, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.PutAsJsonAsync($"/api/componentes/{id}",
            new { codigo, nombre }, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task DeleteComponenteAsync(Guid id, CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();
        var response = await _httpClient.DeleteAsync($"/api/componentes/{id}", ct);
        response.EnsureSuccessStatusCode();
    }

    public async Task UploadDocumentoAsync(
        Stream pdfStream, string fileName, string titulo,
        Guid categoriaId, Guid equipoId, List<Guid> componenteIds,
        Guid? faenaId = null,
        CancellationToken ct = default)
    {
        await SetAuthHeaderAsync();

        using var formData = new MultipartFormDataContent();
        formData.Add(new StreamContent(pdfStream), "pdfFile", fileName);

        var metadata = JsonSerializer.Serialize(new
        {
            titulo,
            categoriaId,
            equipoId,
            componenteIds,
            faenaId
        });
        formData.Add(new StringContent(metadata), "metadata");

        var response = await _httpClient.PostAsync("/api/documentos/upload", formData, ct);
        response.EnsureSuccessStatusCode();
            _logger.LogInformation("Documento subido: {Titulo} [corporativo={EsCorporativo}]",
                titulo, faenaId is null);
        }

        public async Task SubirNuevaVersionAsync(
            Stream pdfStream, string fileName, Guid documentoId,
            string titulo, Guid categoriaId, Guid equipoId, List<Guid> componenteIds,
            CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();

            using var formData = new MultipartFormDataContent();
            formData.Add(new StreamContent(pdfStream), "pdfFile", fileName);

            var metadata = JsonSerializer.Serialize(new
            {
                titulo,
                categoriaId,
                equipoId,
                componenteIds,
                documentoId
            });
            formData.Add(new StringContent(metadata), "metadata");

            var response = await _httpClient.PostAsync("/api/documentos/upload", formData, ct);
            response.EnsureSuccessStatusCode();
            _logger.LogInformation("Nueva versión subida para DocId={DocId}: {Titulo}",
                documentoId, titulo);
        }

        public async Task<List<AdminDocumentoItemDto>> GetDocumentosAdminAsync(CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();
            return await _httpClient.GetFromJsonAsync<List<AdminDocumentoItemDto>>(
                "/api/admin/documentos", JsonOptions, ct) ?? new();
        }

        public async Task MarcarDocumentoObsoletoAsync(Guid id, CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();
            var response = await _httpClient.PostAsync(
                $"/api/admin/documentos/{id}/obsoletizar", null, ct);
            response.EnsureSuccessStatusCode();
        }

        public async Task ReactivarDocumentoAsync(Guid id, CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();
            var response = await _httpClient.PostAsync(
                $"/api/admin/documentos/{id}/reactivar", null, ct);
            response.EnsureSuccessStatusCode();
        }

        public async Task<List<AdminDocumentoItemDto>> GetDocumentosResumenHomeAsync(CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();
            return await _httpClient.GetFromJsonAsync<List<AdminDocumentoItemDto>>(
                "/api/documentos/sincronizar?desde=2000-01-01T00:00:00Z", JsonOptions, ct) ?? new();
        }

        public async Task AprobarVersionAsync(Guid versionId, CancellationToken ct = default)
        {
            await SetAuthHeaderAsync();
            var response = await _httpClient.PostAsJsonAsync(
                $"/api/documentos/versiones/{versionId}/aprobar",
                new { notas = "Aprobado desde panel admin" }, JsonOptions, ct);
            response.EnsureSuccessStatusCode();
        }
    }
