using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Enums;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class UsuarioFaenaConfiguration : IEntityTypeConfiguration<UsuarioFaena>
{
    public void Configure(EntityTypeBuilder<UsuarioFaena> builder)
    {
        builder.ToTable("UsuariosFaenas");
        builder.HasKey(uf => new { uf.UsuarioId, uf.FaenaId, uf.Rol });

        builder.Property(uf => uf.Rol)
            .IsRequired()
            .HasConversion<string>()
            .HasMaxLength(30);

        builder.Property(uf => uf.FechaAsignacion).IsRequired();
        builder.Property(uf => uf.AsignadoPorUsuarioId).IsRequired();

        builder.HasOne(uf => uf.Usuario)
            .WithMany(u => u.Faenas)
            .HasForeignKey(uf => uf.UsuarioId)
            .OnDelete(DeleteBehavior.Cascade);

        builder.HasOne(uf => uf.Faena)
            .WithMany()
            .HasForeignKey(uf => uf.FaenaId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
