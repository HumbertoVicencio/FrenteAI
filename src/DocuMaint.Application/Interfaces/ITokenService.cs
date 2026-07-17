namespace DocuMaint.Application.Interfaces;

public interface ITokenService
{
    string GenerarToken(Guid usuarioId, string email, List<string> roles, Guid empresaId, Guid? faenaId = null);
}
