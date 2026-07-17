using DocuMaint.Maui.Interfaces;

namespace DocuMaint.Maui.Services;

public class AuthTokenProvider : IAuthTokenProvider
{
    private const string TokenKey = "DocuMaint.JwtToken";

    public async Task<string> GetTokenAsync()
    {
        var token = await SecureStorage.Default.GetAsync(TokenKey);
        return token ?? throw new InvalidOperationException("No hay token JWT almacenado. Inicie sesión primero.");
    }

    public Task SaveTokenAsync(string token)
    {
        return SecureStorage.Default.SetAsync(TokenKey, token);
    }

    public Task ClearTokenAsync()
    {
        SecureStorage.Default.Remove(TokenKey);
        return Task.CompletedTask;
    }
}
