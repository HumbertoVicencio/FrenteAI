using System.Security.Cryptography;

namespace DocuMaint.Maui.Services;

public class DatabaseKeyService
{
    private const string KeyAlias = "DocuMaint.DbEncryptionKey";
    private const string SaltAlias = "DocuMaint.AesSalt";
    private const int KeySizeBits = 256;
    private const int Pbkdf2Iterations = 100_000;

    private string? _cachedKey;

    public async Task InitializeAsync()
    {
        _cachedKey = await GetOrCreateKeyAsync();
    }

    public string GetCachedKey()
    {
        if (_cachedKey is null)
            throw new InvalidOperationException(
                "DatabaseKeyService no inicializado. Llame InitializeAsync() durante el arranque.");
        return _cachedKey;
    }

    public async Task<string> GetOrCreateKeyAsync()
    {
        var existing = await SecureStorage.Default.GetAsync(KeyAlias);

        if (!string.IsNullOrEmpty(existing))
        {
            _cachedKey = existing;
            return existing;
        }

        var nuevaClave = Convert.ToHexString(RandomNumberGenerator.GetBytes(32));
        await SecureStorage.Default.SetAsync(KeyAlias, nuevaClave);
        _cachedKey = nuevaClave;
        return nuevaClave;
    }

    public async Task<byte[]> DeriveAesKeyAsync()
    {
        var masterKey = _cachedKey ?? await GetOrCreateKeyAsync();
        var salt = await GetOrCreateSaltAsync();

        return Rfc2898DeriveBytes.Pbkdf2(
            masterKey,
            salt,
            Pbkdf2Iterations,
            HashAlgorithmName.SHA256,
            KeySizeBits / 8);
    }

    public async Task DeleteKeyAsync()
    {
        SecureStorage.Default.Remove(KeyAlias);
        SecureStorage.Default.Remove(SaltAlias);
        _cachedKey = null;
    }

    private static async Task<byte[]> GetOrCreateSaltAsync()
    {
        var existing = await SecureStorage.Default.GetAsync(SaltAlias);

        if (!string.IsNullOrEmpty(existing))
            return Convert.FromBase64String(existing);

        var nuevoSalt = RandomNumberGenerator.GetBytes(32);
        await SecureStorage.Default.SetAsync(SaltAlias, Convert.ToBase64String(nuevoSalt));

        return nuevoSalt;
    }
}
