using System.Net.Http.Json;
using System.Text.Json;
using System.Text.Json.Serialization;
using DocuMaint.Maui.Interfaces;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Maui.Services;

public class AuthService
{
    private readonly HttpClient _httpClient;
    private readonly ILogger<AuthService> _logger;

    private static readonly JsonSerializerOptions JsonOptions = new()
    {
        PropertyNameCaseInsensitive = true
    };

    public AuthService(HttpClient httpClient, ILogger<AuthService> logger)
    {
        _httpClient = httpClient;
        _logger = logger;
    }

    public async Task<LoginResult> LoginAsync(string email, string password, CancellationToken ct = default)
    {
        var request = new { email, password };
        var response = await _httpClient.PostAsJsonAsync("/api/auth/login", request, JsonOptions, ct);

        var body = await response.Content.ReadAsStringAsync(ct);

        if ((int)response.StatusCode == 403)
        {
            var error = JsonSerializer.Deserialize<ErrorResponse>(body, JsonOptions);
            if (error?.Code == "REQUIRE_PASSWORD_CHANGE")
            {
                return new LoginResult
                {
                    RequirePasswordChange = true,
                    UsuarioId = error.UsuarioId,
                    Email = error.Email,
                    EmpresaId = error.EmpresaId
                };
            }
        }

        response.EnsureSuccessStatusCode();

        var result = JsonSerializer.Deserialize<LoginSuccessResponse>(body, JsonOptions)!;
        return new LoginResult
        {
            Token = result.Token,
            UsuarioId = result.Usuario.Id,
            Email = result.Usuario.Email,
            Nombre = result.Usuario.Nombre,
            Rol = result.Usuario.Rol,
            EmpresaId = result.Usuario.EmpresaId,
            Faenas = result.Usuario.Faenas
        };
    }

    public async Task<LoginResult> ChangePasswordAsync(Guid usuarioId, string nuevaPassword, CancellationToken ct = default)
    {
        var request = new { nuevaPassword };
        var response = await _httpClient.PostAsJsonAsync("/api/auth/change-password", request, JsonOptions, ct);
        response.EnsureSuccessStatusCode();
        return new LoginResult { RequirePasswordChange = false };
    }
}

public class LoginResult
{
    public string? Token { get; set; }
    public Guid UsuarioId { get; set; }
    public string? Email { get; set; }
    public string? Nombre { get; set; }
    public string? Rol { get; set; }
    public Guid EmpresaId { get; set; }
    public bool RequirePasswordChange { get; set; }
    public List<FaenaInfo>? Faenas { get; set; }
}

public class FaenaInfo
{
    [JsonPropertyName("faenaId")]
    public Guid FaenaId { get; set; }

    [JsonPropertyName("nombre")]
    public string Nombre { get; set; } = null!;

    [JsonPropertyName("rol")]
    public string Rol { get; set; } = null!;
}

internal class LoginSuccessResponse
{
    [JsonPropertyName("token")]
    public string Token { get; set; } = null!;

    [JsonPropertyName("usuario")]
    public UsuarioInfo Usuario { get; set; } = null!;
}

internal class UsuarioInfo
{
    [JsonPropertyName("id")]
    public Guid Id { get; set; }

    [JsonPropertyName("email")]
    public string Email { get; set; } = null!;

    [JsonPropertyName("nombre")]
    public string Nombre { get; set; } = null!;

    [JsonPropertyName("rol")]
    public string Rol { get; set; } = null!;

    [JsonPropertyName("empresaId")]
    public Guid EmpresaId { get; set; }

    [JsonPropertyName("faenas")]
    public List<FaenaInfo> Faenas { get; set; } = new();
}

internal class ErrorResponse
{
    [JsonPropertyName("code")]
    public string? Code { get; set; }

    [JsonPropertyName("usuarioId")]
    public Guid UsuarioId { get; set; }

    [JsonPropertyName("email")]
    public string? Email { get; set; }

    [JsonPropertyName("empresaId")]
    public Guid EmpresaId { get; set; }
}
