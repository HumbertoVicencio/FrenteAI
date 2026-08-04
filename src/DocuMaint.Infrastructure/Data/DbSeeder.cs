using System.Security.Cryptography;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using DocuMaint.Infrastructure.Auth;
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

        // Los valores por defecto son los mismos de siempre (empresa/admin ficticios para
        // desarrollo local). En un ambiente real se sobrescriben vía config (Seed:CompanyName,
        // Seed:CompanyRut, Seed:AdminEmail, Seed:AdminName, Seed:AdminPassword) para no dejar
        // sembrada una empresa/cuenta falsa con password conocida en la base de datos real.
        var companyName = config["Seed:CompanyName"] ?? "Minera Andina";
        var companyRut = config["Seed:CompanyRut"] ?? "76.123.456-7";
        var adminEmail = config["Seed:AdminEmail"] ?? "admin@minera.com";
        var adminName = config["Seed:AdminName"] ?? "Administrador Minera";
        var adminPassword = config["Seed:AdminPassword"] ?? "Mineria2026!";

        var empresa = new Empresa(companyName, companyRut, seedUserId);
        db.Empresas.Add(empresa);

        var faena = new Faena(empresa.Id, "Faena Norte", "Región de Antofagasta, Chile", seedUserId);
        db.Faenas.Add(faena);

        var passwordHash = PasswordHasher.Hash(adminPassword);

        var admin = new User(
            adminEmail, adminName,
            passwordHash, UserRole.ValidadorDocumentos, empresa.Id, seedUserId, debeCambiarPassword: false);
        admin.AsignarFaena(faena.Id, UserRole.ValidadorDocumentos, seedUserId);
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
        
        logger.LogInformation("Seed: siembra de datos completada exitosamente.");
    }
}
