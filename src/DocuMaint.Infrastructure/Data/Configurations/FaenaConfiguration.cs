using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class FaenaConfiguration : IEntityTypeConfiguration<Faena>
{
    public void Configure(EntityTypeBuilder<Faena> builder)
    {
        builder.ToTable("Faenas");
        builder.HasKey(f => f.Id);
        builder.Property(f => f.Nombre).IsRequired().HasMaxLength(200);
        builder.Property(f => f.Ubicacion).IsRequired(false).HasMaxLength(300);
        builder.Property(f => f.FechaCreacion).IsRequired();
        builder.Property(f => f.Activo).HasDefaultValue(true);

        builder.HasIndex(f => new { f.EmpresaId, f.Nombre }).IsUnique();

        builder.HasOne(f => f.Empresa)
            .WithMany(e => e.Faenas)
            .HasForeignKey(f => f.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(f => f.Equipos)
            .WithOne(e => e.Faena)
            .HasForeignKey(e => e.FaenaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(f => f.Documentos)
            .WithOne(d => d.Faena!)
            .HasForeignKey(d => d.FaenaId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
