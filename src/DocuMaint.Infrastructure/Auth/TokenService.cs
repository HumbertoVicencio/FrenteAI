using System.IdentityModel.Tokens.Jwt;
using System.Security.Claims;
using System.Text;
using DocuMaint.Application.Interfaces;
using Microsoft.IdentityModel.Tokens;

namespace DocuMaint.Infrastructure.Auth;

public class TokenService : ITokenService
{
    private readonly string _key;
    private readonly string _issuer;
    private readonly string _audience;

    public TokenService(string key, string issuer, string audience)
    {
        _key = key;
        _issuer = issuer;
        _audience = audience;
    }

    public string GenerarToken(Guid usuarioId, string email, List<string> roles, Guid empresaId, Guid? faenaId = null)
    {
        var claims = new List<Claim>
        {
            new(ClaimTypes.NameIdentifier, usuarioId.ToString()),
            new(ClaimTypes.Email, email ?? string.Empty),
            new("EmpresaId", empresaId.ToString())
        };

        foreach (var rol in roles.Where(r => !string.IsNullOrEmpty(r)).Distinct())
            claims.Add(new Claim("role", rol));

        if (faenaId.HasValue)
            claims.Add(new Claim("FaenaId", faenaId.Value.ToString()));

        var key = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(_key));
        var creds = new SigningCredentials(key, SecurityAlgorithms.HmacSha256);

        var token = new JwtSecurityToken(
            issuer: _issuer, audience: _audience, claims: claims,
            expires: DateTime.UtcNow.AddHours(8), signingCredentials: creds);

        return new JwtSecurityTokenHandler().WriteToken(token);
    }
}
