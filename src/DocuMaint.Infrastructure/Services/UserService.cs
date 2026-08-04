using System.Security.Cryptography;
using System.Text;
using AutoMapper;
using AutoMapper.QueryableExtensions;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Application.Interfaces;
using DocuMaint.Infrastructure.Auth;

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
    private readonly IMapper _mapper;
    private readonly ILogger<UserService> _logger;

    private const string Chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789";
    private static readonly char[] Specials = { '!', '@', '#', '$', '%' };

    public UserService(AppDbContext db, IEmailService emailService, IMapper mapper, ILogger<UserService> logger)
    {
        _db = db;
        _emailService = emailService;
        _mapper = mapper;
        _logger = logger;
    }

    public async Task<InvitarUsuarioResultDto> InvitarUsuarioAsync(
        InvitarUsuarioRequestDto request, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        // empresaIdActor == null significa que quien invita es SysAdmin (puede invitar a
        // cualquier faena de cualquier empresa). Si no es null (AdminEmpresa), solo puede
        // invitar dentro de su propia empresa. En ambos casos, el usuario nuevo queda
        // asociado a la empresa REAL dueña de la faena (no a la del que invita — antes este
        // método recibía la empresa del actor y la usaba también para el usuario nuevo, lo
        // que rompía la invitación entre empresas para SysAdmin).
        var faena = await _db.Faenas
            .FirstOrDefaultAsync(f => f.Id == request.SiteId, ct)
            ?? throw new InvalidOperationException("Faena no encontrada.");

        if (empresaIdActor.HasValue && faena.EmpresaId != empresaIdActor.Value)
            throw new InvalidOperationException("Faena no encontrada.");

        var empresaId = faena.EmpresaId;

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
                    request.Email, request.FullName,
                    PasswordHasher.Hash(tempPassword), request.Role,
                    empresaId, usuarioAdminId, debeCambiarPassword: true);
                _db.Usuarios.Add(usuario);
                await _db.SaveChangesAsync(ct);
            }
            else
            {
                usuario.CambiarPassword(PasswordHasher.Hash(tempPassword));
            }

            usuario.AsignarFaena(request.SiteId, request.Role, usuarioAdminId);
            await _db.SaveChangesAsync(ct);
            await transaction.CommitAsync(ct);
        }
        catch
        {
            await transaction.RollbackAsync(ct);
            throw;
        }

        var html = GenerarEmailInvitacion(request.FullName, request.Email, tempPassword,
            faena.Nombre, empresaId, request.Role);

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
            request.Email, faena.Nombre, request.Role, emailEnviado);

        return new InvitarUsuarioResultDto
        {
            UserId = usuario.Id,
            Email = request.Email,
            EmailEnviado = emailEnviado
        };
    }

    public async Task CambiarPasswordAsync(Guid usuarioId, string nuevaPassword, CancellationToken ct = default)
    {
        var usuario = await _db.Usuarios.FindAsync(new object[] { usuarioId }, ct)
            ?? throw new InvalidOperationException("Usuario no encontrado.");

        usuario.CambiarPassword(PasswordHasher.Hash(nuevaPassword));
        await _db.SaveChangesAsync(ct);

        _logger.LogInformation("Password cambiado para usuario {UsuarioId}", usuarioId);
    }

    public async Task<bool> ValidarCredencialesAsync(string email, string password, CancellationToken ct = default)
    {
        var usuario = await _db.Usuarios
            .FirstOrDefaultAsync(u => u.Email == email.ToLowerInvariant() && u.Activo, ct);

        if (usuario is null) return false;

        return PasswordHasher.Verify(password, usuario.PasswordHash);
    }

    public async Task<AuthUserDto?> GetByEmailAsync(string email, CancellationToken ct = default)
    {
        var u = await _db.Usuarios
            .Include(x => x.Empresa)
            .Include(x => x.Faenas).ThenInclude(f => f.Faena)
            .FirstOrDefaultAsync(x => x.Email == email.ToLowerInvariant() && x.Activo, ct);

        if (u == null) return null;

        return new AuthUserDto
        {
            Id = u.Id,
            Email = u.Email,
            FullName = u.NombreCompleto,
            EmpresaId = u.EmpresaId,
            Role = u.Rol.ToString(),
            MustChangePassword = u.DebeCambiarPassword,
            Sites = u.Faenas.Select(f => new AuthUserFaenaDto
            {
                SiteId = f.FaenaId,
                Name = f.Faena?.Nombre ?? "Sin nombre",
                Role = f.Rol.ToString()
            }).ToList()
        };
    }

    // Usado por la pantalla "Selecciona tu faena" (post-login / cambio desde el drawer en el
    // cliente Android): a diferencia de FaenasController (SysAdmin/AdminEmpresa únicamente),
    // esto solo devuelve las faenas asignadas al propio usuario autenticado. IgnoreQueryFilters()
    // es necesario porque el filtro global de Document depende de FaenaActualId, que en este
    // punto del flujo (usuario multi-faena antes de elegir) todavía es null — sin esto,
    // DocumentCount daría 0 para cualquier faena con documentos reales.
    public async Task<List<FaenaDto>> ObtenerFaenasAsignadasAsync(Guid usuarioId, CancellationToken ct = default)
    {
        var faenaIds = await _db.UsuariosFaenas
            .Where(uf => uf.UsuarioId == usuarioId)
            .Select(uf => uf.FaenaId)
            .Distinct()
            .ToListAsync(ct);

        var faenas = await _db.Faenas.IgnoreQueryFilters()
            .Include(f => f.Empresa)
            .Where(f => faenaIds.Contains(f.Id) && f.Activo)
            .OrderBy(f => f.Nombre)
            .ProjectTo<FaenaDto>(_mapper.ConfigurationProvider)
            .ToListAsync(ct);

        // El DocumentCount que trae el mapeo de FaenaDto (Faena.Documentos.Count) solo cuenta
        // documentos con FaenaId asignado exactamente a esa faena — un documento con FaenaId
        // null es "compartido" (visible en cualquier faena de la empresa, mismo criterio que el
        // filtro global de Document en AppDbContext) y quedaba fuera de ese conteo. Se recalcula
        // acá para que coincida con lo que el usuario realmente ve al elegir esa faena.
        for (var i = 0; i < faenas.Count; i++)
        {
            var faena = faenas[i];
            var count = await _db.Documentos.IgnoreQueryFilters()
                .CountAsync(d => d.FaenaId == faena.Id
                    || (d.FaenaId == null && d.EmpresaId == faena.EmpresaId), ct);
            faenas[i] = faena with { DocumentCount = count };
        }

        return faenas;
    }

    public async Task<List<UsuarioAdminDto>> GetUsuariosByEmpresaAsync(Guid empresaId, CancellationToken ct = default)
    {
        return await _db.Usuarios
            .Where(u => u.EmpresaId == empresaId)
            .OrderBy(u => u.NombreCompleto)
            .ProjectTo<UsuarioAdminDto>(_mapper.ConfigurationProvider)
            .ToListAsync(ct);
    }

    public async Task<UsuarioAdminDto> ActivarUsuarioAsync(Guid id, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        var usuario = await FindUsuarioConAccesoAsync(id, empresaIdActor, ct);
        usuario.MarcarActivo(usuarioAdminId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<UsuarioAdminDto>(usuario);
    }

    public async Task<UsuarioAdminDto> DesactivarUsuarioAsync(Guid id, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        var usuario = await FindUsuarioConAccesoAsync(id, empresaIdActor, ct);
        usuario.MarcarInactivo(usuarioAdminId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<UsuarioAdminDto>(usuario);
    }

    public async Task<UsuarioAdminDto> AsignarFaenaAsync(Guid usuarioId, AsignarFaenaRequest request, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        var usuario = await FindUsuarioConAccesoAsync(usuarioId, empresaIdActor, ct);

        var faena = await _db.Faenas.FirstOrDefaultAsync(f => f.Id == request.FaenaId, ct)
            ?? throw new InvalidOperationException("Faena no encontrada.");
        if (faena.EmpresaId != usuario.EmpresaId)
            throw new InvalidOperationException("La faena no pertenece a la empresa del usuario.");

        usuario.AsignarFaena(request.FaenaId, request.Role, adminId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<UsuarioAdminDto>(usuario);
    }

    public async Task<UsuarioAdminDto> QuitarFaenaAsync(Guid usuarioId, Guid faenaId, UserRole rol, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        var usuario = await FindUsuarioConAccesoAsync(usuarioId, empresaIdActor, ct);
        usuario.QuitarFaena(faenaId, rol);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<UsuarioAdminDto>(usuario);
    }

    public async Task<UsuarioAdminDto> CambiarRolEmpresaAsync(Guid usuarioId, CambiarRolEmpresaRequest request, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default)
    {
        var usuario = await FindUsuarioConAccesoAsync(usuarioId, empresaIdActor, ct);
        usuario.CambiarRolEmpresa(request.Role, adminId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<UsuarioAdminDto>(usuario);
    }

    // Busca un usuario ya validando que quien gestiona tenga permiso: SysAdmin (empresaIdActor
    // == null) puede gestionar cualquiera; AdminEmpresa solo usuarios de su propia empresa.
    // Reutilizado por Activar/Desactivar/AsignarFaena/QuitarFaena/CambiarRolEmpresa — antes
    // Activar/Desactivar no tenían este chequeo, dejando gestionar usuarios de OTRA empresa.
    private async Task<User> FindUsuarioConAccesoAsync(Guid id, Guid? empresaIdActor, CancellationToken ct)
    {
        var usuario = await _db.Usuarios.Include(u => u.Faenas).ThenInclude(f => f.Faena)
            .FirstOrDefaultAsync(u => u.Id == id, ct)
            ?? throw new KeyNotFoundException($"Usuario {id} no encontrado.");

        if (empresaIdActor.HasValue && usuario.EmpresaId != empresaIdActor.Value)
            throw new UnauthorizedAccessException("No tiene permiso para gestionar este usuario.");

        return usuario;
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
