namespace DocuMaint.Application.DTOs.Componente;

public record CreateComponentRequest
{
    public Guid EquipmentId { get; init; }
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
}
