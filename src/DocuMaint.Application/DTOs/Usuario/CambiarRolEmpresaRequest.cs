using DocuMaint.Domain.Enums;

namespace DocuMaint.Application.DTOs.Usuario;

public record CambiarRolEmpresaRequest
{
    public UserRole Role { get; init; }
}
