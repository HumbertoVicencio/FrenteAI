namespace DocuMaint.Application.DTOs.Usuario;

public record SelectTenantRequestDto
{
    public Guid SiteId { get; init; }
}
