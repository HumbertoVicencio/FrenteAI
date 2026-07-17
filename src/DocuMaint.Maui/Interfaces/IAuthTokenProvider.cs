namespace DocuMaint.Maui.Interfaces;

public interface IAuthTokenProvider
{
    Task<string> GetTokenAsync();
    Task SaveTokenAsync(string token);
    Task ClearTokenAsync();
}
