using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class ComponentConfiguration : IEntityTypeConfiguration<Component>
{
    public void Configure(EntityTypeBuilder<Component> builder)
    {
        builder.ToTable("Componentes");
        builder.HasKey(c => c.Id);

        builder.Property(c => c.Codigo).IsRequired().HasMaxLength(50);
        builder.HasIndex(c => new { c.EmpresaId, c.EquipoId, c.Codigo })
            .IsUnique()
            .HasFilter("[Activo] = 1");

        builder.Property(c => c.Nombre).IsRequired().HasMaxLength(200);
        builder.Property(c => c.FechaCreacion).IsRequired();
        builder.Property(c => c.FechaModificacion).IsRequired(false);
        builder.Property(c => c.Activo).HasDefaultValue(true);

        builder.HasOne(c => c.Empresa)
            .WithMany()
            .HasForeignKey(c => c.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasOne(c => c.Equipo)
            .WithMany(e => e.Componentes)
            .HasForeignKey(c => c.EquipoId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
