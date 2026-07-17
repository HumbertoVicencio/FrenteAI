using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Domain.Entities;

namespace DocuMaint.Application.Users;

public interface IUserService
{
    Task<User?> GetByEmailAsync(string email, CancellationToken ct = default);
    Task<bool> ValidarCredencialesAsync(string email, string password, CancellationToken ct = default);
    Task CambiarPasswordAsync(Guid usuarioId, string nuevaPassword, CancellationToken ct = default);
    Task<InvitarUsuarioResultDto> InvitarUsuarioAsync(InvitarUsuarioRequestDto request, Guid usuarioAdminId, Guid empresaId, CancellationToken ct = default);
}
