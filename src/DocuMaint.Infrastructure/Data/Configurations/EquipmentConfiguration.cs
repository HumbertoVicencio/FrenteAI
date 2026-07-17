using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class EquipmentConfiguration : IEntityTypeConfiguration<Equipment>
{
    public void Configure(EntityTypeBuilder<Equipment> builder)
    {
        builder.ToTable("Equipos");
        builder.HasKey(e => e.Id);

        builder.Property(e => e.Codigo).IsRequired().HasMaxLength(50);
        builder.HasIndex(e => new { e.EmpresaId, e.FaenaId, e.Codigo })
            .IsUnique()
            .HasFilter("[Activo] = 1");

        builder.Property(e => e.Nombre).IsRequired().HasMaxLength(200);
        builder.Property(e => e.FechaCreacion).IsRequired();
        builder.Property(e => e.FechaModificacion).IsRequired(false);
        builder.Property(e => e.Activo).HasDefaultValue(true);

        builder.HasOne(e => e.Empresa)
            .WithMany()
            .HasForeignKey(e => e.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(e => e.Faena)
            .WithMany(f => f.Equipos)
            .HasForeignKey(e => e.FaenaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(e => e.Componentes)
            .WithOne(c => c.Equipo)
            .HasForeignKey(c => c.EquipoId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(e => e.Documentos)
            .WithOne(d => d.Equipo)
            .HasForeignKey(d => d.EquipoId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
