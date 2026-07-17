using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class DocumentConfiguration : IEntityTypeConfiguration<Document>
{
    public void Configure(EntityTypeBuilder<Document> builder)
    {
        builder.ToTable("Documentos");
        builder.HasKey(d => d.Id);

        builder.Property(d => d.Titulo).IsRequired().HasMaxLength(300);
        builder.Property(d => d.NombreArchivo).IsRequired().HasMaxLength(500);
        builder.Property(d => d.ContentType).IsRequired().HasMaxLength(100).HasDefaultValue("application/pdf");
        builder.Property(d => d.TamanoBytes).IsRequired();
        builder.Property(d => d.FechaCreacion).IsRequired();
        builder.Property(d => d.FechaModificacion).IsRequired(false);
        builder.Property(d => d.Activo).HasDefaultValue(true);

        builder.HasOne(d => d.Empresa)
            .WithMany()
            .HasForeignKey(d => d.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(d => d.Faena)
            .WithMany(f => f.Documentos)
            .HasForeignKey(d => d.FaenaId)
            .IsRequired(false)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(d => d.Categoria)
            .WithMany(c => c.Documentos)
            .HasForeignKey(d => d.CategoriaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(d => d.Equipo)
            .WithMany(e => e.Documentos)
            .HasForeignKey(d => d.EquipoId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(d => d.UsuarioCreador)
            .WithMany(u => u.DocumentosCreados)
            .HasForeignKey(d => d.UsuarioCreadorId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasIndex(d => new { d.EmpresaId, d.FaenaId, d.CategoriaId, d.EquipoId });

        builder.HasIndex(d => new { d.EmpresaId, d.Titulo })
            .IsUnique()
            .HasFilter("[Activo] = 1");
    }
}
