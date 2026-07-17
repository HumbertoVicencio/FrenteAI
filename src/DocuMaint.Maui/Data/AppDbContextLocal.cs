using DocuMaint.Maui.Models;
using DocuMaint.Maui.Services;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Maui.Data;

public class AppDbContextLocal : DbContext
{
    private readonly DatabaseKeyService _keyService;
    private static bool _sqliteInitialized;

    public DbSet<DocumentoLocal> Documentos => Set<DocumentoLocal>();
    public DbSet<CategoriaLocal> Categorias => Set<CategoriaLocal>();
    public DbSet<EquipoLocal> Equipos => Set<EquipoLocal>();
    public DbSet<ComponenteLocal> Componentes => Set<ComponenteLocal>();
    public DbSet<DocumentoComponenteLocal> DocumentosComponentes => Set<DocumentoComponenteLocal>();

    public AppDbContextLocal(DatabaseKeyService keyService)
    {
        _keyService = keyService;
    }

    protected override void OnConfiguring(DbContextOptionsBuilder optionsBuilder)
    {
        if (!_sqliteInitialized)
        {
            SQLitePCL.Batteries_V2.Init();
            _sqliteInitialized = true;
        }

        var dbPath = Path.Combine(FileSystem.AppDataDirectory, "documaint.db");

        optionsBuilder.UseSqlite(
            $"Data Source={dbPath};Password={_keyService.GetCachedKey()}");
    }

    protected override void OnModelCreating(ModelBuilder modelBuilder)
    {
        modelBuilder.Entity<CategoriaLocal>(entity =>
        {
            entity.ToTable("Categorias");
            entity.HasKey(c => c.Id);
            entity.Property(c => c.Id).ValueGeneratedNever();
            entity.HasIndex(c => c.Nombre).IsUnique();
        });

        modelBuilder.Entity<EquipoLocal>(entity =>
        {
            entity.ToTable("Equipos");
            entity.HasKey(e => e.Id);
            entity.Property(e => e.Id).ValueGeneratedNever();
            entity.HasIndex(e => e.Codigo).IsUnique();
        });

        modelBuilder.Entity<ComponenteLocal>(entity =>
        {
            entity.ToTable("Componentes");
            entity.HasKey(c => c.Id);
            entity.Property(c => c.Id).ValueGeneratedNever();
            entity.HasIndex(c => new { c.EquipoId, c.Codigo }).IsUnique();
            entity.HasOne(c => c.Equipo)
                .WithMany()
                .HasForeignKey(c => c.EquipoId);
        });

        modelBuilder.Entity<DocumentoLocal>(entity =>
        {
            entity.ToTable("Documentos");
            entity.HasKey(d => d.Id);
            entity.Property(d => d.Id).ValueGeneratedNever();
            entity.HasOne(d => d.Categoria)
                .WithMany()
                .HasForeignKey(d => d.CategoriaId);

            entity.HasOne(d => d.Equipo)
                .WithMany()
                .HasForeignKey(d => d.EquipoId);

            entity.HasIndex(d => d.VersionId).IsUnique();
            entity.HasIndex(d => new { d.EquipoId, d.CategoriaId });
        });

        modelBuilder.Entity<DocumentoComponenteLocal>(entity =>
        {
            entity.ToTable("DocumentosComponentes");
            entity.HasKey(dc => new { dc.DocumentoId, dc.ComponenteId });

            entity.HasOne(dc => dc.Documento)
                .WithMany(d => d.DocumentoComponentes)
                .HasForeignKey(dc => dc.DocumentoId)
                .OnDelete(DeleteBehavior.Cascade);

            entity.HasOne(dc => dc.Componente)
                .WithMany()
                .HasForeignKey(dc => dc.ComponenteId)
                .OnDelete(DeleteBehavior.Cascade);
        });
    }
}
