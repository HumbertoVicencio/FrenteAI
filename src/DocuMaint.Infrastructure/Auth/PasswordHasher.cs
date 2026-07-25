using System.Security.Cryptography;

namespace DocuMaint.Infrastructure.Auth;

/// <summary>
/// Centraliza la lógica de hashing y verificación de contraseñas usando PBKDF2-SHA256.
/// Uso de CryptographicOperations.FixedTimeEquals para prevenir timing attacks.
/// </summary>
public static class PasswordHasher
{
    private const int SaltSize = 16;
    private const int HashSize = 32;
    private const int Iterations = 100_000;

    public static string Hash(string password)
    {
        var salt = RandomNumberGenerator.GetBytes(SaltSize);
        var hash = Rfc2898DeriveBytes.Pbkdf2(
            password, salt, Iterations, HashAlgorithmName.SHA256, HashSize);

        var result = new byte[SaltSize + HashSize];
        Array.Copy(salt, 0, result, 0, SaltSize);
        Array.Copy(hash, 0, result, SaltSize, HashSize);
        return Convert.ToBase64String(result);
    }

    public static bool Verify(string password, string storedHash)
    {
        var bytes = Convert.FromBase64String(storedHash);
        var salt = bytes[..SaltSize];
        var hash = bytes[SaltSize..];
        var computed = Rfc2898DeriveBytes.Pbkdf2(
            password, salt, Iterations, HashAlgorithmName.SHA256, HashSize);
        return CryptographicOperations.FixedTimeEquals(hash, computed);
    }
}
