using AutoMapper;
using AutoMapper.QueryableExtensions;
using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Entities;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Infrastructure.Services;

public class AdminService : IAdminService
{
    private readonly AppDbContext _db;
    private readonly IMapper _mapper;

    public AdminService(AppDbContext db, IMapper mapper)
    {
        _db = db;
        _mapper = mapper;
    }

    public async Task<List<EmpresaDto>> GetEmpresasAsync(CancellationToken ct = default)
    {
        return await _db.Empresas.IgnoreQueryFilters().OrderBy(e => e.Nombre)
            .ProjectTo<EmpresaDto>(_mapper.ConfigurationProvider).ToListAsync(ct);
    }

    public async Task<EmpresaDto> GetEmpresaByIdAsync(Guid id, CancellationToken ct = default)
    {
        var entity = await _db.Empresas.IgnoreQueryFilters()
            .Include(e => e.Faenas).Include(e => e.Usuarios)
            .FirstOrDefaultAsync(e => e.Id == id, ct)
            ?? throw new KeyNotFoundException($"Empresa {id} no encontrada.");
        return _mapper.Map<EmpresaDto>(entity);
    }

    public async Task<EmpresaDto> CreateEmpresaAsync(CreateEmpresaRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = new Empresa(request.Name, request.Rut, usuarioId);
        _db.Empresas.Add(entity);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EmpresaDto>(entity);
    }

    public async Task<EmpresaDto> UpdateEmpresaAsync(Guid id, UpdateEmpresaRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Empresas.IgnoreQueryFilters().FirstOrDefaultAsync(e => e.Id == id, ct)
            ?? throw new KeyNotFoundException($"Empresa {id} no encontrada.");
        entity.Actualizar(request.Name, request.Rut, usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EmpresaDto>(entity);
    }

    public async Task DeleteEmpresaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Empresas.IgnoreQueryFilters().FirstOrDefaultAsync(e => e.Id == id, ct)
            ?? throw new KeyNotFoundException($"Empresa {id} no encontrada.");
        entity.MarcarInactivo(usuarioId);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<EmpresaDto> ActivarEmpresaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Empresas.IgnoreQueryFilters().FirstOrDefaultAsync(e => e.Id == id, ct)
            ?? throw new KeyNotFoundException($"Empresa {id} no encontrada.");
        entity.MarcarActivo(usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EmpresaDto>(entity);
    }

    public async Task<List<FaenaDto>> GetFaenasAsync(Guid empresaId, CancellationToken ct = default)
    {
        return await _db.Faenas.IgnoreQueryFilters().Include(f => f.Empresa)
            .Where(f => f.EmpresaId == empresaId).OrderBy(f => f.Nombre)
            .ProjectTo<FaenaDto>(_mapper.ConfigurationProvider).ToListAsync(ct);
    }

    public async Task<FaenaDto> GetFaenaByIdAsync(Guid id, CancellationToken ct = default)
    {
        var entity = await _db.Faenas.IgnoreQueryFilters().Include(f => f.Empresa)
            .FirstOrDefaultAsync(f => f.Id == id, ct)
            ?? throw new KeyNotFoundException($"Faena {id} no encontrada.");
        return _mapper.Map<FaenaDto>(entity);
    }

    public async Task<FaenaDto> CreateFaenaAsync(CreateFaenaRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = new Faena(request.EmpresaId, request.Name, request.Location, usuarioId);
        _db.Faenas.Add(entity);
        await _db.SaveChangesAsync(ct);
        // FaenaDto.CompanyName se mapea desde Empresa.Nombre; sin cargar la navegación,
        // AutoMapper la resuelve como null (Empresa no viene incluida en una entidad recién
        // insertada) y el cliente Android rechaza el campo no-nulable.
        await _db.Entry(entity).Reference(f => f.Empresa).LoadAsync(ct);
        return _mapper.Map<FaenaDto>(entity);
    }

    public async Task<FaenaDto> UpdateFaenaAsync(Guid id, UpdateFaenaRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Faenas.IgnoreQueryFilters().Include(f => f.Empresa)
            .FirstOrDefaultAsync(f => f.Id == id, ct)
            ?? throw new KeyNotFoundException($"Faena {id} no encontrada.");
        entity.Actualizar(request.Name, request.Location, usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<FaenaDto>(entity);
    }

    public async Task DeleteFaenaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Faenas.IgnoreQueryFilters().FirstOrDefaultAsync(f => f.Id == id, ct)
            ?? throw new KeyNotFoundException($"Faena {id} no encontrada.");
        entity.MarcarInactivo(usuarioId);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<FaenaDto> ActivarFaenaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Faenas.IgnoreQueryFilters().Include(f => f.Empresa)
            .FirstOrDefaultAsync(f => f.Id == id, ct)
            ?? throw new KeyNotFoundException($"Faena {id} no encontrada.");
        entity.MarcarActivo(usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<FaenaDto>(entity);
    }
}
