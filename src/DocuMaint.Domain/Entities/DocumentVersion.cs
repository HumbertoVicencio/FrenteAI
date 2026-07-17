using DocuMaint.Domain.Enums;

namespace DocuMaint.Domain.Entities;

public class DocumentVersion : EntityBase
{
    public Guid DocumentoId { get; private set; }
    public int NumeroVersion { get; private set; }
    public string RutaAlmacenamiento { get; private set; } = null!;
    public string? VectorNamespaceId { get; private set; }
    public VersionStatus Estado { get; private set; }
    public string? NotasValidacion { get; private set; }
    public DateTime? FechaValidacion { get; private set; }
    public Guid? ValidadorId { get; private set; }

    public Document Documento { get; private set; } = null!;

    private DocumentVersion() { }

    public DocumentVersion(
        Guid documentoId,
        int numeroVersion,
        string rutaAlmacenamiento,
        Guid usuarioCreadorId)
    {
        DocumentoId = documentoId;
        NumeroVersion = numeroVersion;
        RutaAlmacenamiento = rutaAlmacenamiento;
        Estado = VersionStatus.Pending;
        UsuarioCreadorId = usuarioCreadorId;
    }

    public void Aprobar(Guid validadorId, string vectorNamespaceId)
    {
        if (Estado != VersionStatus.Pending)
            throw new InvalidOperationException(
                $"Solo versiones en estado Pending pueden ser aprobadas. Estado actual: {Estado}.");

        Estado = VersionStatus.Approved;
        ValidadorId = validadorId;
        FechaValidacion = DateTime.UtcNow;
        VectorNamespaceId = vectorNamespaceId;
        MarcarModificado(validadorId);
    }

    public void Rechazar(Guid validadorId, string notas)
    {
        if (Estado != VersionStatus.Pending)
            throw new InvalidOperationException(
                $"Solo versiones en estado Pending pueden ser rechazadas. Estado actual: {Estado}.");

        Estado = VersionStatus.Rejected;
        ValidadorId = validadorId;
        FechaValidacion = DateTime.UtcNow;
        NotasValidacion = notas;
        MarcarModificado(validadorId);
    }

    public void Archivar(Guid usuarioId)
    {
        if (Estado != VersionStatus.Approved)
            throw new InvalidOperationException(
                $"Solo versiones en estado Approved pueden ser archivadas. Estado actual: {Estado}.");

        Estado = VersionStatus.Archived;
        MarcarModificado(usuarioId);
    }

    public void Reactivar(Guid usuarioId)
    {
        if (Estado != VersionStatus.Archived)
            throw new InvalidOperationException(
                $"Solo versiones en estado Archived pueden ser reactivadas. Estado actual: {Estado}.");

        Estado = VersionStatus.Approved;
        MarcarModificado(usuarioId);
    }

    public void Deprecar(Guid usuarioId)
    {
        Estado = VersionStatus.Deprecated;
        MarcarModificado(usuarioId);
    }

    public void LimpiarVectorNamespace()
    {
        VectorNamespaceId = null;
    }
}
