using AutoMapper;
using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Componente;
using DocuMaint.Application.DTOs.Documento;
using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Application.DTOs.Usuario;
using DocuMaint.Domain.Entities;

namespace DocuMaint.Application.Mapping;

public class DocuMaintProfile : Profile
{
    public DocuMaintProfile()
    {
        CreateMap<Category, CategoryDto>()
            .ForMember(d => d.Name, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.Description, o => o.MapFrom(s => s.Descripcion))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.UpdatedAt, o => o.MapFrom(s => s.FechaModificacion))
            .ForMember(d => d.DocumentCount, o => o.MapFrom(s => s.Documentos.Count(d => d.Activo)));

        CreateMap<Equipment, EquipmentDto>()
            .ForMember(d => d.Code, o => o.MapFrom(s => s.Codigo))
            .ForMember(d => d.Name, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.ComponentCount, o => o.MapFrom(s => s.Componentes.Count(c => c.Activo)))
            .ForMember(d => d.DocumentCount, o => o.MapFrom(s => s.Documentos.Count(d => d.Activo)));

        CreateMap<Component, ComponentDto>()
            .ForMember(d => d.Code, o => o.MapFrom(s => s.Codigo))
            .ForMember(d => d.Name, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.EquipmentId, o => o.MapFrom(s => s.EquipoId))
            .ForMember(d => d.EquipmentCode, o => o.MapFrom(s => s.Equipo != null ? s.Equipo.Codigo : ""))
            .ForMember(d => d.EquipmentName, o => o.MapFrom(s => s.Equipo != null ? s.Equipo.Nombre : ""))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.DocumentCount, o => o.MapFrom(s => s.DocumentoComponentes.Count(dc => dc.Documento.Activo)));

        CreateMap<Document, DocumentDto>()
            .ForMember(d => d.Title, o => o.MapFrom(s => s.Titulo))
            .ForMember(d => d.FileName, o => o.MapFrom(s => s.NombreArchivo))
            .ForMember(d => d.SizeBytes, o => o.MapFrom(s => s.TamanoBytes))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.CategoryId, o => o.MapFrom(s => s.CategoriaId))
            .ForMember(d => d.EquipmentId, o => o.MapFrom(s => s.EquipoId))
            .ForMember(d => d.CategoryName, o => o.MapFrom(s => s.Categoria.Nombre))
            .ForMember(d => d.EquipmentCode, o => o.MapFrom(s => s.Equipo.Codigo))
            .ForMember(d => d.EquipmentName, o => o.MapFrom(s => s.Equipo.Nombre))
            .ForMember(d => d.Components, o => o.MapFrom(s => s.DocumentoComponentes.Select(dc => new ComponenteResumenDto
            { Id = dc.Componente.Id, Code = dc.Componente.Codigo, Name = dc.Componente.Nombre })))
            .ForMember(d => d.ActiveVersion, o => o.MapFrom(s => s.ObtenerVersionActiva()))
            .ForMember(d => d.VersionHistory, o => o.Ignore());

        CreateMap<DocumentVersion, DocumentVersionDto>()
            .ForMember(d => d.VersionNumber, o => o.MapFrom(s => s.NumeroVersion))
            .ForMember(d => d.Status, o => o.MapFrom(s => s.Estado.ToString()))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.ValidationDate, o => o.MapFrom(s => s.FechaValidacion))
            // CreatedBy/ValidatedBy quedan deliberadamente en null acá (requieren resolver el
            // nombre del Usuario por Id, que este mapeo simple no hace) — los consumidores que
            // sí necesitan esos nombres reales los resuelven a mano (ver
            // DocumentService.ObtenerHistorialVersionesAsync).
            .ForMember(d => d.CreatedBy, o => o.Ignore())
            .ForMember(d => d.ValidatedBy, o => o.Ignore());

        CreateMap<Empresa, EmpresaDto>()
            .ForMember(d => d.Name, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.SiteCount, o => o.MapFrom(s => s.Faenas.Count))
            .ForMember(d => d.UserCount, o => o.MapFrom(s => s.Usuarios.Count));

        CreateMap<Faena, FaenaDto>()
            .ForMember(d => d.Name, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.Location, o => o.MapFrom(s => s.Ubicacion))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.CompanyName, o => o.MapFrom(s => s.Empresa.Nombre))
            .ForMember(d => d.EquipmentCount, o => o.MapFrom(s => s.Equipos.Count))
            .ForMember(d => d.DocumentCount, o => o.MapFrom(s => s.Documentos.Count));

        CreateMap<User, UsuarioAdminDto>()
            .ForMember(d => d.FullName, o => o.MapFrom(s => s.NombreCompleto))
            .ForMember(d => d.CompanyRole, o => o.MapFrom(s => s.Rol.ToString()))
            .ForMember(d => d.IsActive, o => o.MapFrom(s => s.Activo))
            .ForMember(d => d.CreatedAt, o => o.MapFrom(s => s.FechaCreacion))
            .ForMember(d => d.Sites, o => o.MapFrom(s => s.Faenas.Select(f => new UsuarioSiteDto
            {
                FaenaId = f.FaenaId,
                FaenaName = f.Faena.Nombre,
                Role = f.Rol.ToString()
            })));
    }
}
