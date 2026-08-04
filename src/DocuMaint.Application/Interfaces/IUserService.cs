using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Domain.Entities;
namespace DocuMaint.Application.Interfaces;

public interface IUserService
{
    Task<AuthUserDto?> GetByEmailAsync(string email, CancellationToken ct = default);
    Task<List<FaenaDto>> ObtenerFaenasAsignadasAsync(Guid usuarioId, CancellationToken ct = default);
    Task<bool> ValidarCredencialesAsync(string email, string password, CancellationToken ct = default);
    Task CambiarPasswordAsync(Guid usuarioId, string nuevaPassword, CancellationToken ct = default);
    Task<InvitarUsuarioResultDto> InvitarUsuarioAsync(InvitarUsuarioRequestDto request, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default);
    Task<List<UsuarioAdminDto>> GetUsuariosByEmpresaAsync(Guid empresaId, CancellationToken ct = default);
    Task<UsuarioAdminDto> ActivarUsuarioAsync(Guid id, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default);
    Task<UsuarioAdminDto> DesactivarUsuarioAsync(Guid id, Guid usuarioAdminId, Guid? empresaIdActor, CancellationToken ct = default);
    Task<UsuarioAdminDto> AsignarFaenaAsync(Guid usuarioId, AsignarFaenaRequest request, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default);
    Task<UsuarioAdminDto> QuitarFaenaAsync(Guid usuarioId, Guid faenaId, DocuMaint.Domain.Enums.UserRole rol, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default);
    Task<UsuarioAdminDto> CambiarRolEmpresaAsync(Guid usuarioId, CambiarRolEmpresaRequest request, Guid adminId, Guid? empresaIdActor, CancellationToken ct = default);
}
