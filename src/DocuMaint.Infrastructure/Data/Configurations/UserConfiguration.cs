using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class UserConfiguration : IEntityTypeConfiguration<User>
{
    public void Configure(EntityTypeBuilder<User> builder)
    {
        builder.ToTable("Usuarios");
        builder.HasKey(u => u.Id);

        builder.Property(u => u.Email).IsRequired().HasMaxLength(256);
        builder.HasIndex(u => u.Email).IsUnique().HasFilter("[Activo] = 1");

        builder.Property(u => u.NombreCompleto).IsRequired().HasMaxLength(200);
        builder.Property(u => u.PasswordHash).IsRequired().HasMaxLength(512);
        builder.Property(u => u.Rol).IsRequired().HasConversion<string>().HasMaxLength(30);
        builder.Property(u => u.DebeCambiarPassword).HasDefaultValue(false);
        builder.Property(u => u.Activo).HasDefaultValue(true);
        builder.Property(u => u.FechaCreacion).IsRequired();
        builder.Property(u => u.FechaModificacion).IsRequired(false);

        builder.HasOne(u => u.Empresa)
            .WithMany(e => e.Usuarios)
            .HasForeignKey(u => u.EmpresaId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(u => u.DocumentosCreados)
            .WithOne(d => d.UsuarioCreador!)
            .HasForeignKey(d => d.UsuarioCreadorId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(u => u.VersionesCreadas)
            .WithOne()
            .HasForeignKey(v => v.UsuarioCreadorId)
            .OnDelete(DeleteBehavior.Restrict);

        builder.HasMany(u => u.VersionesValidadas)
            .WithOne()
            .HasForeignKey(v => v.ValidadorId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
