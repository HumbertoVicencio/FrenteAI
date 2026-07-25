namespace DocuMaint.Application.DTOs.Empresa;

public record UpdateEmpresaRequest
{
    public string Name { get; init; } = null!;
    public string Rut { get; init; } = null!;
}
