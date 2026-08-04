using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class QnaQueryDocumentoCitadoConfiguration : IEntityTypeConfiguration<QnaQueryDocumentoCitado>
{
    public void Configure(EntityTypeBuilder<QnaQueryDocumentoCitado> builder)
    {
        builder.ToTable("QnaQueryDocumentosCitados");

        builder.HasKey(c => c.Id);

        builder.Property(c => c.DocumentoId)
            .IsRequired();

        builder.Property(c => c.DocumentoTitulo)
            .IsRequired()
            .HasMaxLength(300);

        // "Manuales más consultados por la IA" agrupa por DocumentoId sobre todo el log.
        builder.HasIndex(c => c.DocumentoId);

        builder.HasOne(c => c.QnaQueryLog)
            .WithMany(q => q.DocumentosCitados)
            .HasForeignKey(c => c.QnaQueryLogId)
            .OnDelete(DeleteBehavior.Cascade);
    }
}
