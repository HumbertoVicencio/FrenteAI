using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize]
public class CategoriasController : BaseController
{
    private readonly ITaxonomyService _taxonomy;

    public CategoriasController(ITaxonomyService taxonomy)
    {
        _taxonomy = taxonomy;
    }

    // Lectura: cualquier usuario autenticado (la Biblioteca la usa para filtrar por categoría).
    [HttpGet]
    public async Task<ActionResult<List<CategoryDto>>> GetAll([FromQuery] bool incluirInactivos, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetCategoriasAsync(incluirInactivos, ct));
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<CategoryDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetCategoriaByIdAsync(id, ct));
    }

    // Escritura: solo AdminDocumentos.
    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost]
    public async Task<ActionResult<CategoryDto>> Create(CreateCategoryRequest request, CancellationToken ct)
    {
        var result = await _taxonomy.CreateCategoriaAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPut("{id:guid}")]
    public async Task<ActionResult<CategoryDto>> Update(Guid id, UpdateCategoryRequest request, CancellationToken ct)
    {
        return Ok(await _taxonomy.UpdateCategoriaAsync(id, request, GetUsuarioId(), ct));
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _taxonomy.DeleteCategoriaAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }

    [Authorize(Roles = "AdminDocumentos")]
    [HttpPost("{id:guid}/activar")]
    public async Task<ActionResult<CategoryDto>> Activate(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.ActivarCategoriaAsync(id, GetUsuarioId(), ct));
    }
}
