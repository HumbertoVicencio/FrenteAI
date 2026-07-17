using System.Security.Cryptography;

namespace DocuMaint.Maui.Services;

public class SecureFileStorageService
{
    private readonly DatabaseKeyService _keyService;

    public SecureFileStorageService(DatabaseKeyService keyService)
    {
        _keyService = keyService;
    }

    public async Task<string> SaveEncryptedAsync(Stream pdfStream, string fileNameOriginal)
    {
        var aesKey = await _keyService.DeriveAesKeyAsync();
        var iv = RandomNumberGenerator.GetBytes(16);

        var encryptedFileName = $"{Guid.NewGuid():N}.enc";
        var encryptedPath = Path.Combine(FileSystem.AppDataDirectory, encryptedFileName);

        var fileStream = File.Create(encryptedPath);
        try
        {
            await fileStream.WriteAsync(iv, 0, iv.Length);

            using var aes = Aes.Create();
            aes.Key = aesKey;
            aes.IV = iv;
            aes.Mode = CipherMode.CBC;
            aes.Padding = PaddingMode.PKCS7;

            using var encryptor = aes.CreateEncryptor();
            using (var cryptoStream = new CryptoStream(fileStream, encryptor, CryptoStreamMode.Write, leaveOpen: true))
            {
                await pdfStream.CopyToAsync(cryptoStream);
                cryptoStream.FlushFinalBlock();
            }

            await fileStream.FlushAsync();
        }
        finally
        {
            await fileStream.DisposeAsync();
        }

        return encryptedPath;
    }

    public async Task<Stream> GetDecryptedStreamAsync(string rutaEncriptada)
    {
        var aesKey = await _keyService.DeriveAesKeyAsync();

        await using var fileStream = File.OpenRead(rutaEncriptada);

        var iv = new byte[16];
        var bytesRead = await fileStream.ReadAsync(iv, 0, 16);
        if (bytesRead != 16)
            throw new InvalidDataException("Archivo corrupto: no se pudo leer el IV.");

        using var aes = Aes.Create();
        aes.Key = aesKey;
        aes.IV = iv;
        aes.Mode = CipherMode.CBC;
        aes.Padding = PaddingMode.PKCS7;

        using var decryptor = aes.CreateDecryptor();
        using var cryptoStream = new CryptoStream(fileStream, decryptor, CryptoStreamMode.Read, leaveOpen: true);

        var memoryStream = new MemoryStream();
        await cryptoStream.CopyToAsync(memoryStream);
        memoryStream.Position = 0;

        return memoryStream;
    }

    public Task DeleteAsync(string rutaEncriptada)
    {
        if (File.Exists(rutaEncriptada))
            File.Delete(rutaEncriptada);

        return Task.CompletedTask;
    }
}
