using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Componente;

namespace DocuMaint.Application.Interfaces;

public interface ITaxonomyService
{
    Task<List<CategoryDto>> GetCategoriasAsync(bool incluirInactivos = false, CancellationToken ct = default);
    Task<CategoryDto> GetCategoriaByIdAsync(Guid id, CancellationToken ct = default);
    Task<CategoryDto> CreateCategoriaAsync(CreateCategoryRequest request, Guid usuarioId, CancellationToken ct = default);
    Task<CategoryDto> UpdateCategoriaAsync(Guid id, UpdateCategoryRequest request, Guid usuarioId, CancellationToken ct = default);
    Task DeleteCategoriaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
    Task<CategoryDto> ActivarCategoriaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);

    Task<List<EquipmentDto>> GetEquiposAsync(bool incluirInactivos = false, CancellationToken ct = default);
    Task<EquipmentDto> GetEquipoByIdAsync(Guid id, CancellationToken ct = default);
    Task<EquipmentDto> CreateEquipoAsync(CreateEquipmentRequest request, Guid usuarioId, CancellationToken ct = default);
    Task<EquipmentDto> UpdateEquipoAsync(Guid id, UpdateEquipmentRequest request, Guid usuarioId, CancellationToken ct = default);
    Task DeleteEquipoAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
    Task<EquipmentDto> ActivarEquipoAsync(Guid id, Guid usuarioId, CancellationToken ct = default);

    Task<List<ComponentDto>> GetComponentesAsync(Guid? equipoId = null, bool incluirInactivos = false, CancellationToken ct = default);
    Task<ComponentDto> GetComponenteByIdAsync(Guid id, CancellationToken ct = default);
    Task<ComponentDto> CreateComponenteAsync(CreateComponentRequest request, Guid usuarioId, CancellationToken ct = default);
    Task<ComponentDto> UpdateComponenteAsync(Guid id, UpdateComponentRequest request, Guid usuarioId, CancellationToken ct = default);
    Task DeleteComponenteAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
    Task<ComponentDto> ActivarComponenteAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
}
