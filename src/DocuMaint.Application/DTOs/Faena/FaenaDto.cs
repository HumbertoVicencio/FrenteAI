namespace DocuMaint.Application.DTOs.Faena;

public record FaenaDto
{
    public Guid Id { get; init; }
    public Guid EmpresaId { get; init; }
    public string CompanyName { get; init; } = null!;
    public string Name { get; init; } = null!;
    public string? Location { get; init; }
    public bool IsActive { get; init; }
    public DateTime CreatedAt { get; init; }
    public int EquipmentCount { get; init; }
    public int DocumentCount { get; init; }
}
