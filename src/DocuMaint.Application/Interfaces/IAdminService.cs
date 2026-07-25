using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Faena;

namespace DocuMaint.Application.Interfaces;

public interface IAdminService
{
    Task<List<EmpresaDto>> GetEmpresasAsync(CancellationToken ct = default);
    Task<EmpresaDto> GetEmpresaByIdAsync(Guid id, CancellationToken ct = default);
    Task<EmpresaDto> CreateEmpresaAsync(CreateEmpresaRequest request, Guid usuarioId, CancellationToken ct = default);
    Task<EmpresaDto> UpdateEmpresaAsync(Guid id, UpdateEmpresaRequest request, Guid usuarioId, CancellationToken ct = default);
    Task DeleteEmpresaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
    Task<EmpresaDto> ActivarEmpresaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);

    Task<List<FaenaDto>> GetFaenasAsync(Guid empresaId, CancellationToken ct = default);
    Task<FaenaDto> GetFaenaByIdAsync(Guid id, CancellationToken ct = default);
    Task<FaenaDto> CreateFaenaAsync(CreateFaenaRequest request, Guid usuarioId, CancellationToken ct = default);
    Task<FaenaDto> UpdateFaenaAsync(Guid id, UpdateFaenaRequest request, Guid usuarioId, CancellationToken ct = default);
    Task DeleteFaenaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
    Task<FaenaDto> ActivarFaenaAsync(Guid id, Guid usuarioId, CancellationToken ct = default);
}
