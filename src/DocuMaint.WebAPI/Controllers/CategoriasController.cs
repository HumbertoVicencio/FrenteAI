using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.Interfaces;
using Microsoft.AspNetCore.Authorization;
using Microsoft.AspNetCore.Mvc;

namespace DocuMaint.WebAPI.Controllers;

[Authorize(Roles = "AdminDocumentos")]
public class CategoriasController : BaseController
{
    private readonly ITaxonomyService _taxonomy;

    public CategoriasController(ITaxonomyService taxonomy)
    {
        _taxonomy = taxonomy;
    }

    [HttpGet]
    public async Task<ActionResult<List<CategoryDto>>> GetAll(CancellationToken ct)
    {
        return Ok(await _taxonomy.GetCategoriasAsync(ct));
    }

    [HttpGet("{id:guid}")]
    public async Task<ActionResult<CategoryDto>> GetById(Guid id, CancellationToken ct)
    {
        return Ok(await _taxonomy.GetCategoriaByIdAsync(id, ct));
    }

    [HttpPost]
    public async Task<ActionResult<CategoryDto>> Create(CreateCategoryRequest request, CancellationToken ct)
    {
        var result = await _taxonomy.CreateCategoriaAsync(request, GetUsuarioId(), ct);
        return CreatedAtAction(nameof(GetById), new { id = result.Id }, result);
    }

    [HttpPut("{id:guid}")]
    public async Task<ActionResult<CategoryDto>> Update(Guid id, UpdateCategoryRequest request, CancellationToken ct)
    {
        return Ok(await _taxonomy.UpdateCategoriaAsync(id, request, GetUsuarioId(), ct));
    }

    [HttpDelete("{id:guid}")]
    public async Task<ActionResult> Delete(Guid id, CancellationToken ct)
    {
        await _taxonomy.DeleteCategoriaAsync(id, GetUsuarioId(), ct);
        return NoContent();
    }
}
