using System.Security.Cryptography;
using System.Text;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Users;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.Services;

public class UserService : IUserService
{
    private readonly AppDbContext _db;
    private readonly IEmailService _emailService;
    private readonly ILogger<UserService> _logger;

    private const string Chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static readonly char[] Specials = { '!', '@', '#', '$', '%' };

    public UserService(AppDbContext db, IEmailService emailService, ILogger<UserService> logger)
    {
        _db = db;
        _emailService = emailService;
        _logger = logger;
    }

    public async Task<InvitarUsuarioResultDto> InvitarUsuarioAsync(
        InvitarUsuarioRequestDto request, Guid usuarioAdminId, Guid empresaId, CancellationToken ct = default)
    {
        var faena = await _db.Faenas
            .FirstOrDefaultAsync(f => f.Id == request.FaenaId && f.EmpresaId == empresaId, ct)
            ?? throw new InvalidOperationException("Faena no encontrada.");

        var tempPassword = GenerarPasswordTemporal();
        User usuario;

        await using var transaction = await _db.Database.BeginTransactionAsync(ct);
        try
        {
            usuario = await _db.Usuarios
                .FirstOrDefaultAsync(u => u.Email == request.Email.ToLowerInvariant(), ct);

            if (usuario is null)
            {
                usuario = new User(
                    request.Email, request.NombreCompleto,
                    HashPassword(tempPassword), request.Rol,
                    empresaId, usuarioAdminId, debeCambiarPassword: true);
                _db.Usuarios.Add(usuario);
                await _db.SaveChangesAsync(ct);
            }
            else
            {
                usuario.CambiarPassword(HashPassword(tempPassword));
            }

            usuario.AsignarFaena(request.FaenaId, request.Rol, usuarioAdminId);
            await _db.SaveChangesAsync(ct);
            await transaction.CommitAsync(ct);
        }
        catch
        {
            await transaction.RollbackAsync(ct);
            throw;
        }

        var html = GenerarEmailInvitacion(request.NombreCompleto, request.Email, tempPassword,
            faena.Nombre, empresaId, request.Rol);

        var emailEnviado = false;

        try
        {
            await _emailService.SendEmailAsync(request.Email,
                "Bienvenido a DocuMaint — Credenciales de acceso", html, ct);
            emailEnviado = true;
            _logger.LogInformation("Email enviado a {Email} con credenciales temporales", request.Email);
        }
        catch (Exception ex)
        {
            _logger.LogWarning(ex,
                "No se pudo enviar el email a {Email}. El usuario fue creado exitosamente igual. " +
                "Razón: {Error}", request.Email, ex.InnerException?.Message ?? ex.Message);
            emailEnviado = false;
        }

        _logger.LogInformation("Usuario {Email} invitado a faena {Faena} como {Rol}. Email enviado: {Enviado}",
            request.Email, faena.Nombre, request.Rol, emailEnviado);

        return new InvitarUsuarioResultDto
        {
            UsuarioId = usuario.Id,
            Email = request.Email,
            EmailEnviado = emailEnviado
        };
    }

    public async Task CambiarPasswordAsync(Guid usuarioId, string nuevaPassword, CancellationToken ct = default)
    {
        var usuario = await _db.Usuarios.FindAsync(new object[] { usuarioId }, ct)
            ?? throw new InvalidOperationException("Usuario no encontrado.");

        usuario.CambiarPassword(HashPassword(nuevaPassword));
        await _db.SaveChangesAsync(ct);

        _logger.LogInformation("Password cambiado para usuario {UsuarioId}", usuarioId);
    }

    public async Task<bool> ValidarCredencialesAsync(string email, string password, CancellationToken ct = default)
    {
        var usuario = await _db.Usuarios
            .FirstOrDefaultAsync(u => u.Email == email.ToLowerInvariant() && u.Activo, ct);

        if (usuario is null) return false;

        return VerifyPassword(password, usuario.PasswordHash);
    }

    public async Task<User?> GetByEmailAsync(string email, CancellationToken ct = default)
    {
        return await _db.Usuarios
            .Include(u => u.Empresa)
            .Include(u => u.Faenas).ThenInclude(f => f.Faena)
            .FirstOrDefaultAsync(u => u.Email == email.ToLowerInvariant() && u.Activo, ct);
    }

    private static string GenerarPasswordTemporal(int length = 10)
    {
        var sb = new StringBuilder(length);
        var bytes = RandomNumberGenerator.GetBytes(length * 4);

        for (var i = 0; i < length - 1; i++)
        {
            var idx = BitConverter.ToUInt32(bytes, i * 4) % (uint)Chars.Length;
            sb.Append(Chars[(int)idx]);
        }

        var specialIdx = RandomNumberGenerator.GetInt32(0, Specials.Length);
        sb.Append(Specials[specialIdx]);

        return sb.ToString();
    }

    private static string HashPassword(string password)
    {
        var salt = RandomNumberGenerator.GetBytes(16);
        var hash = Rfc2898DeriveBytes.Pbkdf2(password, salt, 100_000, HashAlgorithmName.SHA256, 32);
        var result = new byte[16 + 32];
        Array.Copy(salt, 0, result, 0, 16);
        Array.Copy(hash, 0, result, 16, 32);
        return Convert.ToBase64String(result);
    }

    private static bool VerifyPassword(string password, string storedHash)
    {
        var bytes = Convert.FromBase64String(storedHash);
        var salt = bytes[..16];
        var hash = bytes[16..];
        var computed = Rfc2898DeriveBytes.Pbkdf2(password, salt, 100_000, HashAlgorithmName.SHA256, 32);
        return CryptographicOperations.FixedTimeEquals(hash, computed);
    }

    private static string GenerarEmailInvitacion(string nombre, string email, string password,
        string faena, Guid empresaId, UserRole rol)
    {
        var rolTexto = rol switch
        {
            UserRole.SysAdmin => "Administrador del Sistema",
            UserRole.AdminEmpresa => "Administrador de Empresa",
            UserRole.AdminDocumentos => "Administrador de Documentos",
            UserRole.ValidadorDocumentos => "Validador de Documentos",
            UserRole.Tecnico => "Técnico de Mantenimiento",
            UserRole.VisualizadorDocumento => "Visualizador de Documentos",
            _ => rol.ToString()
        };

        using var stream = typeof(UserService).Assembly
            .GetManifestResourceStream("DocuMaint.Infrastructure.EmailTemplates.Invitacion.html");
        if (stream is null) return string.Empty;

        using var reader = new StreamReader(stream);
        var template = reader.ReadToEnd();

        return template
            .Replace("{{Nombre}}", nombre)
            .Replace("{{Email}}", email)
            .Replace("{{Password}}", password)
            .Replace("{{Rol}}", rolTexto)
            .Replace("{{Faena}}", faena)
            .Replace("{{Anio}}", DateTime.UtcNow.Year.ToString());
    }
}
