using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class DocumentVersionConfiguration : IEntityTypeConfiguration<DocumentVersion>
{
    public void Configure(EntityTypeBuilder<DocumentVersion> builder)
    {
        builder.ToTable("DocumentoVersiones");

        builder.HasKey(v => v.Id);

        builder.Property(v => v.NumeroVersion)
            .IsRequired();

        builder.HasIndex(v => new { v.DocumentoId, v.NumeroVersion })
            .IsUnique();

        builder.Property(v => v.RutaAlmacenamiento)
            .IsRequired()
            .HasMaxLength(1000);

        builder.Property(v => v.VectorNamespaceId)
            .IsRequired(false)
            .HasMaxLength(200);

        builder.Property(v => v.Estado)
            .IsRequired()
            .HasConversion<string>()
            .HasMaxLength(20);

        builder.Property(v => v.NotasValidacion)
            .IsRequired(false)
            .HasMaxLength(1000);

        builder.Property(v => v.FechaValidacion)
            .IsRequired(false);

        builder.Property(v => v.ValidadorId)
            .IsRequired(false);

        builder.Property(v => v.FechaCreacion)
            .IsRequired();

        builder.Property(v => v.FechaModificacion)
            .IsRequired(false);

        builder.Property(v => v.UsuarioCreadorId)
            .IsRequired();

        builder.Property(v => v.UsuarioModificadorId)
            .IsRequired(false);

        builder.Property(v => v.Activo)
            .HasDefaultValue(true);

        builder.HasOne(v => v.Documento)
            .WithMany(d => d.Versiones)
            .HasForeignKey(v => v.DocumentoId)
            .OnDelete(DeleteBehavior.Cascade);

        builder.HasIndex(v => new { v.DocumentoId, v.Estado })
            .HasFilter("[Estado] = 'Approved'");
    }
}
