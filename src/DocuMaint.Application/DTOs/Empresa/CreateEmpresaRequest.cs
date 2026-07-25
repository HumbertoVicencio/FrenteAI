namespace DocuMaint.Application.DTOs.Empresa;

public record CreateEmpresaRequest
{
    public string Name { get; init; } = null!;
    public string Rut { get; init; } = null!;
}
