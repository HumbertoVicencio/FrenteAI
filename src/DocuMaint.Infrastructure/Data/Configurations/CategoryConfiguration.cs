using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class CategoryConfiguration : IEntityTypeConfiguration<Category>
{
    public void Configure(EntityTypeBuilder<Category> builder)
    {
        builder.ToTable("Categorias");
        builder.HasKey(c => c.Id);

        builder.Property(c => c.Nombre).IsRequired().HasMaxLength(150);
        builder.HasIndex(c => new { c.EmpresaId, c.Nombre })
            .IsUnique()
            .HasFilter("[Activo] = 1");

        builder.Property(c => c.Descripcion).IsRequired(false).HasMaxLength(500);
        builder.Property(c => c.FechaCreacion).IsRequired();
        builder.Property(c => c.FechaModificacion).IsRequired(false);
        builder.Property(c => c.Activo).HasDefaultValue(true);

        builder.HasOne(c => c.Empresa)
            .WithMany()
            .HasForeignKey(c => c.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(c => c.Documentos)
            .WithOne(d => d.Categoria)
            .HasForeignKey(d => d.CategoriaId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
