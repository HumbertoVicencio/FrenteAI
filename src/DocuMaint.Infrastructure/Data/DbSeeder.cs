using System.Security.Cryptography;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Configuration;
using Microsoft.Extensions.DependencyInjection;
using Microsoft.Extensions.Logging;

namespace DocuMaint.Infrastructure.Data;

public static class DbSeeder
{
    public static async Task SeedAsync(IServiceProvider services, CancellationToken ct = default)
    {
        var logger = services.GetRequiredService<ILoggerFactory>().CreateLogger(nameof(DbSeeder));
        var config = services.GetRequiredService<IConfiguration>();

        var connString = config.GetConnectionString("DefaultConnection")
            ?? throw new InvalidOperationException("ConnectionStrings:DefaultConnection no configurado.");

        var options = new DbContextOptionsBuilder<AppDbContext>()
            .UseSqlServer(connString)
            .Options;

        await using var db = new AppDbContext(options);

        if (await db.Empresas.IgnoreQueryFilters().AnyAsync(ct))
        {
            logger.LogInformation("Seed: la base de datos ya contiene datos. Omitiendo.");
            return;
        }

        logger.LogInformation("Seed: iniciando siembra de datos de prueba...");

        var seedUserId = Guid.Parse("AAAAAAAA-AAAA-AAAA-AAAA-AAAAAAAAAAAA");

        var empresa = new Empresa("Minera Andina", "76.123.456-7", seedUserId);
        db.Empresas.Add(empresa);

        var faena = new Faena(empresa.Id, "Faena Norte", "Región de Antofagasta, Chile", seedUserId);
        db.Faenas.Add(faena);

        var passwordHash = HashPassword("Mineria2026!");

        var admin = new User(
            "admin@minera.com", "Administrador Minera",
            passwordHash, UserRole.AdminDocumentos, empresa.Id, seedUserId, debeCambiarPassword: false);
        admin.AsignarFaena(faena.Id, UserRole.AdminDocumentos, seedUserId);
        db.Usuarios.Add(admin);

        var tecnico = new User(
            "tecnico@minera.com", "Técnico de Mantenimiento",
            passwordHash, UserRole.Tecnico, empresa.Id, seedUserId, debeCambiarPassword: false);
        tecnico.AsignarFaena(faena.Id, UserRole.Tecnico, seedUserId);
        db.Usuarios.Add(tecnico);

        var categoria = new Category(
            "Procedimiento de Mantenimiento",
            "Documentación técnica de procedimientos de mantenimiento",
            empresa.Id, seedUserId);
        db.Categorias.Add(categoria);

        var equipo = new Equipment(
            "CMN-930E", "Camión Electrónico 930E",
            empresa.Id, faena.Id, seedUserId);
        db.Equipos.Add(equipo);

        var componenteAZ = new Component(
            equipo.Id, "CMP-AZ", "Blower AZ", empresa.Id, seedUserId);
        db.Componentes.Add(componenteAZ);

        var componenteAY = new Component(
            equipo.Id, "CMP-AY", "Blower AY", empresa.Id, seedUserId);
        db.Componentes.Add(componenteAY);

        await db.SaveChangesAsync(ct);

        logger.LogInformation(
            "Seed completado: Empresa={EmpresaId}, Faena={FaenaId}, Admin={AdminId}, Tecnico={TecnicoId}",
            empresa.Id, faena.Id, admin.Id, tecnico.Id);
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
}
