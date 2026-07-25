namespace DocuMaint.Application.DTOs.Componente;

public record ComponentDto
{
    public Guid Id { get; init; }
    public Guid EquipmentId { get; init; }
    public string EquipmentCode { get; init; } = null!;
    public string EquipmentName { get; init; } = null!;
    public string Code { get; init; } = null!;
    public string Name { get; init; } = null!;
    public bool IsActive { get; init; }
    public DateTime CreatedAt { get; init; }
    public DateTime? UpdatedAt { get; init; }
    public int DocumentCount { get; init; }
}
