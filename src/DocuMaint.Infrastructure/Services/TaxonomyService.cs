using AutoMapper;
using AutoMapper.QueryableExtensions;
using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Componente;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.Interfaces;
using DocuMaint.Domain.Entities;
using DocuMaint.Domain.Interfaces;
using DocuMaint.Infrastructure.Data;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Infrastructure.Services;

public class TaxonomyService : ITaxonomyService
{
    private readonly AppDbContext _db;
    private readonly ITenantProvider _tenant;
    private readonly IMapper _mapper;

    public TaxonomyService(AppDbContext db, ITenantProvider tenant, IMapper mapper)
    {
        _db = db;
        _tenant = tenant;
        _mapper = mapper;
    }

    public async Task<List<CategoryDto>> GetCategoriasAsync(bool incluirInactivos = false, CancellationToken ct = default)
    {
        // El query filter global ya excluye inactivas; para el mantenedor (que permite
        // deshabilitar/rehabilitar) hay que verlas todas, pero sin perder el aislamiento
        // por Empresa que el filtro también aplicaba.
        var query = incluirInactivos
            ? _db.Categorias.IgnoreQueryFilters().Where(c => c.EmpresaId == _tenant.EmpresaActualId)
            : _db.Categorias.AsQueryable();
        return await query.OrderBy(c => c.Nombre)
            .ProjectTo<CategoryDto>(_mapper.ConfigurationProvider).ToListAsync(ct);
    }

    public async Task<CategoryDto> GetCategoriaByIdAsync(Guid id, CancellationToken ct = default)
    {
        var entity = await _db.Categorias.Include(c => c.Documentos)
            .FirstOrDefaultAsync(c => c.Id == id, ct)
            ?? throw new KeyNotFoundException($"Categoría {id} no encontrada.");
        return _mapper.Map<CategoryDto>(entity);
    }

    public async Task<CategoryDto> CreateCategoriaAsync(CreateCategoryRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = new Category(request.Name, request.Description, _tenant.EmpresaActualId, usuarioId);
        _db.Categorias.Add(entity);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<CategoryDto>(entity);
    }

    public async Task<CategoryDto> UpdateCategoriaAsync(Guid id, UpdateCategoryRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Categorias.FindAsync(new object[] { id }, ct)
            ?? throw new KeyNotFoundException($"Categoría {id} no encontrada.");
        entity.Actualizar(request.Name, request.Description, usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<CategoryDto>(entity);
    }

    public async Task DeleteCategoriaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Categorias.FindAsync(new object[] { id }, ct)
            ?? throw new KeyNotFoundException($"Categoría {id} no encontrada.");
        entity.MarcarInactivo(usuarioId);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<CategoryDto> ActivarCategoriaAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        // FindAsync respeta el query filter global (Activo == true), así que una categoría
        // ya deshabilitada no aparecería — hay que buscarla ignorando el filtro.
        var entity = await _db.Categorias.IgnoreQueryFilters()
            .FirstOrDefaultAsync(c => c.Id == id && c.EmpresaId == _tenant.EmpresaActualId, ct)
            ?? throw new KeyNotFoundException($"Categoría {id} no encontrada.");
        entity.MarcarActivo(usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<CategoryDto>(entity);
    }

    public async Task<List<EquipmentDto>> GetEquiposAsync(bool incluirInactivos = false, CancellationToken ct = default)
    {
        var query = incluirInactivos
            ? _db.Equipos.IgnoreQueryFilters().Where(e => e.EmpresaId == _tenant.EmpresaActualId)
            : _db.Equipos.AsQueryable();
        return await query.OrderBy(e => e.Codigo)
            .ProjectTo<EquipmentDto>(_mapper.ConfigurationProvider).ToListAsync(ct);
    }

    public async Task<EquipmentDto> GetEquipoByIdAsync(Guid id, CancellationToken ct = default)
    {
        var entity = await _db.Equipos.Include(e => e.Componentes).Include(e => e.Documentos)
            .FirstOrDefaultAsync(e => e.Id == id, ct)
            ?? throw new KeyNotFoundException($"Equipo {id} no encontrado.");
        return _mapper.Map<EquipmentDto>(entity);
    }

    public async Task<EquipmentDto> CreateEquipoAsync(CreateEquipmentRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var faenaId = _tenant.FaenaActualId
            ?? throw new InvalidOperationException(
                "No se puede crear un equipo sin una Faena asignada. Seleccione una faena en su sesión.");

        var entity = new Equipment(request.Code, request.Name,
            _tenant.EmpresaActualId, faenaId, usuarioId);
        _db.Equipos.Add(entity);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EquipmentDto>(entity);
    }

    public async Task<EquipmentDto> UpdateEquipoAsync(Guid id, UpdateEquipmentRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Equipos.FindAsync(new object[] { id }, ct)
            ?? throw new KeyNotFoundException($"Equipo {id} no encontrado.");
        entity.Actualizar(request.Code, request.Name, usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EquipmentDto>(entity);
    }

    public async Task DeleteEquipoAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Equipos.FindAsync(new object[] { id }, ct)
            ?? throw new KeyNotFoundException($"Equipo {id} no encontrado.");
        entity.MarcarInactivo(usuarioId);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<EquipmentDto> ActivarEquipoAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Equipos.IgnoreQueryFilters()
            .FirstOrDefaultAsync(e => e.Id == id && e.EmpresaId == _tenant.EmpresaActualId, ct)
            ?? throw new KeyNotFoundException($"Equipo {id} no encontrado.");
        entity.MarcarActivo(usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<EquipmentDto>(entity);
    }

    public async Task<List<ComponentDto>> GetComponentesAsync(Guid? equipoId = null, bool incluirInactivos = false, CancellationToken ct = default)
    {
        var query = incluirInactivos
            ? _db.Componentes.IgnoreQueryFilters().Where(c => c.EmpresaId == _tenant.EmpresaActualId)
            : _db.Componentes.AsQueryable();
        query = query.Include(c => c.Equipo).Include(c => c.DocumentoComponentes);
        if (equipoId.HasValue) query = query.Where(c => c.EquipoId == equipoId.Value);
        return await query.OrderBy(c => c.Equipo!.Codigo).ThenBy(c => c.Codigo)
            .ProjectTo<ComponentDto>(_mapper.ConfigurationProvider).ToListAsync(ct);
    }

    public async Task<ComponentDto> GetComponenteByIdAsync(Guid id, CancellationToken ct = default)
    {
        var entity = await _db.Componentes.Include(c => c.Equipo).Include(c => c.DocumentoComponentes)
            .ThenInclude(dc => dc.Documento).FirstOrDefaultAsync(c => c.Id == id, ct)
            ?? throw new KeyNotFoundException($"Componente {id} no encontrado.");
        return _mapper.Map<ComponentDto>(entity);
    }

    public async Task<ComponentDto> CreateComponenteAsync(CreateComponentRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = new Component(request.EquipmentId, request.Code, request.Name, _tenant.EmpresaActualId, usuarioId);
        _db.Componentes.Add(entity);
        await _db.SaveChangesAsync(ct);
        await _db.Entry(entity).Reference(c => c.Equipo).LoadAsync(ct);
        return _mapper.Map<ComponentDto>(entity);
    }

    public async Task<ComponentDto> UpdateComponenteAsync(Guid id, UpdateComponentRequest request, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Componentes.Include(c => c.Equipo).FirstOrDefaultAsync(c => c.Id == id, ct)
            ?? throw new KeyNotFoundException($"Componente {id} no encontrado.");
        entity.Actualizar(request.Code, request.Name, usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<ComponentDto>(entity);
    }

    public async Task DeleteComponenteAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Componentes.FindAsync(new object[] { id }, ct)
            ?? throw new KeyNotFoundException($"Componente {id} no encontrado.");
        entity.MarcarInactivo(usuarioId);
        await _db.SaveChangesAsync(ct);
    }

    public async Task<ComponentDto> ActivarComponenteAsync(Guid id, Guid usuarioId, CancellationToken ct = default)
    {
        var entity = await _db.Componentes.IgnoreQueryFilters().Include(c => c.Equipo)
            .FirstOrDefaultAsync(c => c.Id == id && c.EmpresaId == _tenant.EmpresaActualId, ct)
            ?? throw new KeyNotFoundException($"Componente {id} no encontrado.");
        entity.MarcarActivo(usuarioId);
        await _db.SaveChangesAsync(ct);
        return _mapper.Map<ComponentDto>(entity);
    }
}
