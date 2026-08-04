using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Interfaces;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Infrastructure.Data;

public class AppDbContext : DbContext
{
    private readonly ITenantProvider _tenantProvider;

    public Guid EmpresaActualId => _tenantProvider.EmpresaActualId;
    public Guid? FaenaActualId => _tenantProvider.FaenaActualId;

    public DbSet<Empresa> Empresas => Set<Empresa>();
    public DbSet<Faena> Faenas => Set<Faena>();
    public DbSet<User> Usuarios => Set<User>();
    public DbSet<Category> Categorias => Set<Category>();
    public DbSet<Equipment> Equipos => Set<Equipment>();
    public DbSet<Component> Componentes => Set<Component>();
    public DbSet<Document> Documentos => Set<Document>();
    public DbSet<DocumentComponent> DocumentosComponentes => Set<DocumentComponent>();
    public DbSet<DocumentVersion> DocumentoVersiones => Set<DocumentVersion>();
    public DbSet<UsuarioFaena> UsuariosFaenas => Set<UsuarioFaena>();
    public DbSet<QnaQueryLog> QnaQueryLogs => Set<QnaQueryLog>();
    public DbSet<QnaQueryDocumentoCitado> QnaQueryDocumentosCitados => Set<QnaQueryDocumentoCitado>();

    public AppDbContext(DbContextOptions<AppDbContext> options, ITenantProvider tenantProvider)
        : base(options)
    {
        _tenantProvider = tenantProvider;
    }

    internal AppDbContext(DbContextOptions<AppDbContext> options) : base(options)
    {
        _tenantProvider = null!;
    }

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.ApplyConfigurationsFromAssembly(typeof(AppDbContext).Assembly);

        if (_tenantProvider is null) return;

        modelBuilder.Entity<Category>().HasQueryFilter(c =>
            c.EmpresaId == _tenantProvider.EmpresaActualId && c.Activo);

        // FaenaActualId null (usuario multi-faena antes de elegir, o contexto admin sin faena
        // específica) deja pasar equipos de cualquier faena de la empresa — mismo criterio
        // null-safe que ya usa Document más abajo. Antes esto NO comprobaba FaenaId en
        // absoluto: un técnico con acceso a 2+ faenas veía siempre el equipamiento completo
        // de la empresa sin importar cuál tuviera activa.
        modelBuilder.Entity<Equipment>().HasQueryFilter(e =>
            e.EmpresaId == _tenantProvider.EmpresaActualId && e.Activo
            && (_tenantProvider.FaenaActualId == null || e.FaenaId == _tenantProvider.FaenaActualId));

        modelBuilder.Entity<Component>().HasQueryFilter(c =>
            c.EmpresaId == _tenantProvider.EmpresaActualId && c.Activo);

        modelBuilder.Entity<Document>().HasQueryFilter(d =>
            d.EmpresaId == _tenantProvider.EmpresaActualId
            && (d.FaenaId == null || d.FaenaId == _tenantProvider.FaenaActualId));
    }

    public override async Task<int> SaveChangesAsync(CancellationToken cancellationToken = default)
    {
        UpdateAuditFields();
        return await base.SaveChangesAsync(cancellationToken);
    }

    public override int SaveChanges()
    {
        UpdateAuditFields();
        return base.SaveChanges();
    }

    private void UpdateAuditFields()
    {
        var entries = ChangeTracker
            .Entries()
            .Where(e => e is { Entity: EntityBase, State: EntityState.Modified or EntityState.Added });

        foreach (var entry in entries)
        {
            var entity = (EntityBase)entry.Entity;

            if (entry.State == EntityState.Added)
            {
                entry.Property("FechaCreacion").CurrentValue = DateTime.UtcNow;
            }
            else
            {
                entry.Property("FechaModificacion").CurrentValue = DateTime.UtcNow;
            }
        }
    }
}
