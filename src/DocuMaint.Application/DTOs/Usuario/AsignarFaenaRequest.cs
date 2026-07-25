using DocuMaint.Domain.Enums;

namespace DocuMaint.Application.DTOs.Usuario;

public record AsignarFaenaRequest
{
    public Guid FaenaId { get; init; }
    public UserRole Role { get; init; }
}
