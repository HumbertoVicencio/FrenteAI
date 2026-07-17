namespace DocuMaint.Application.DTOs.Empresa;

public class CreateEmpresaRequest
{
    public string Nombre { get; init; } = null!;
    public string Rut { get; init; } = null!;
}
