using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class DocumentComponentConfiguration : IEntityTypeConfiguration<DocumentComponent>
{
    public void Configure(EntityTypeBuilder<DocumentComponent> builder)
    {
        builder.ToTable("DocumentosComponentes");

        builder.HasKey(dc => new { dc.DocumentoId, dc.ComponenteId });

        builder.Property(dc => dc.FechaAsociacion)
            .IsRequired();

        builder.Property(dc => dc.UsuarioAsociadorId)
            .IsRequired();

        builder.HasOne(dc => dc.Documento)
            .WithMany(d => d.DocumentoComponentes)
            .HasForeignKey(dc => dc.DocumentoId)
            .OnDelete(DeleteBehavior.Cascade);

        builder.HasOne(dc => dc.Componente)
            .WithMany(c => c.DocumentoComponentes)
            .HasForeignKey(dc => dc.ComponenteId)
            .OnDelete(DeleteBehavior.Restrict);
    }
}
