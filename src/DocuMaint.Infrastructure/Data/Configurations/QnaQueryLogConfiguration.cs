using DocuMaint.Domain.Entities;
using Microsoft.EntityFrameworkCore;
using Microsoft.EntityFrameworkCore.Metadata.Builders;

namespace DocuMaint.Infrastructure.Data.Configurations;

public class QnaQueryLogConfiguration : IEntityTypeConfiguration<QnaQueryLog>
{
    public void Configure(EntityTypeBuilder<QnaQueryLog> builder)
    {
        builder.ToTable("QnaQueryLogs");

        builder.HasKey(q => q.Id);

        builder.Property(q => q.EmpresaId)
            .IsRequired();

        builder.Property(q => q.FaenaId)
            .IsRequired(false);

        builder.Property(q => q.UsuarioId)
            .IsRequired();

        builder.Property(q => q.EquipoId)
            .IsRequired(false);

        builder.Property(q => q.ComponenteId)
            .IsRequired(false);

        builder.Property(q => q.FueRespondida)
            .IsRequired();

        builder.Property(q => q.FechaCreacion)
            .IsRequired();

        builder.Property(q => q.FechaModificacion)
            .IsRequired(false);

        builder.Property(q => q.UsuarioCreadorId)
            .IsRequired(false);

        builder.Property(q => q.UsuarioModificadorId)
            .IsRequired(false);

        builder.Property(q => q.Activo)
            .HasDefaultValue(true);

        // Consulta principal de analítica: todas las consultas de una empresa (+ faena
        // opcional) ordenadas por fecha — que es exactamente lo que expone GET /api/qna/logs.
        builder.HasIndex(q => new { q.EmpresaId, q.FaenaId, q.FechaCreacion });
    }
}
