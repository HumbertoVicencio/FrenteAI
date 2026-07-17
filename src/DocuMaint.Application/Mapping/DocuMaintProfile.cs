using AutoMapper;
using DocuMaint.Application.DTOs.Categoria;
using DocuMaint.Application.DTOs.Componente;
using DocuMaint.Application.DTOs.Documento;
using DocuMaint.Application.DTOs.Empresa;
using DocuMaint.Application.DTOs.Equipo;
using DocuMaint.Application.DTOs.Faena;
using DocuMaint.Domain.Entities;

namespace DocuMaint.Application.Mapping;

public class DocuMaintProfile : Profile
{
    public DocuMaintProfile()
    {
        CreateMap<Category, CategoryDto>()
            .ForMember(d => d.CantidadDocumentos, o => o.MapFrom(s => s.Documentos.Count(d => d.Activo)));

        CreateMap<Equipment, EquipmentDto>()
            .ForMember(d => d.Descripcion, o => o.MapFrom(s => s.Nombre))
            .ForMember(d => d.Ubicacion, o => o.MapFrom(_ => default(string?)))
            .ForMember(d => d.CantidadComponentes, o => o.MapFrom(s => s.Componentes.Count(c => c.Activo)))
            .ForMember(d => d.CantidadDocumentos, o => o.MapFrom(s => s.Documentos.Count(d => d.Activo)));

        CreateMap<Component, ComponentDto>()
            .ForMember(d => d.EquipoCodigo, o => o.MapFrom(s => s.Equipo != null ? s.Equipo.Codigo : ""))
            .ForMember(d => d.EquipoNombre, o => o.MapFrom(s => s.Equipo != null ? s.Equipo.Nombre : ""))
            .ForMember(d => d.CantidadDocumentos, o => o.MapFrom(s => s.DocumentoComponentes.Count(dc => dc.Documento.Activo)));

        CreateMap<Document, DocumentDto>()
            .ForMember(d => d.CategoriaNombre, o => o.MapFrom(s => s.Categoria.Nombre))
            .ForMember(d => d.EquipoCodigo, o => o.MapFrom(s => s.Equipo.Codigo))
            .ForMember(d => d.EquipoNombre, o => o.MapFrom(s => s.Equipo.Nombre))
            .ForMember(d => d.Componentes, o => o.MapFrom(s => s.DocumentoComponentes.Select(dc => new ComponenteResumenDto
            { Id = dc.Componente.Id, Codigo = dc.Componente.Codigo, Nombre = dc.Componente.Nombre })))
            .ForMember(d => d.VersionActiva, o => o.MapFrom(s => s.Versiones
                .Where(v => v.Estado == Domain.Enums.VersionStatus.Approved)
                .OrderByDescending(v => v.NumeroVersion).FirstOrDefault()))
            .ForMember(d => d.HistorialVersiones, o => o.Ignore());

        CreateMap<DocumentVersion, DocumentVersionDto>()
            .ForMember(d => d.Estado, o => o.MapFrom(s => s.Estado.ToString()))
            .ForMember(d => d.CreadoPor, o => o.Ignore())
            .ForMember(d => d.ValidadoPor, o => o.Ignore());

        CreateMap<Empresa, EmpresaDto>()
            .ForMember(d => d.CantidadFaenas, o => o.MapFrom(s => s.Faenas.Count))
            .ForMember(d => d.CantidadUsuarios, o => o.MapFrom(s => s.Usuarios.Count));

        CreateMap<Faena, FaenaDto>()
            .ForMember(d => d.EmpresaNombre, o => o.MapFrom(s => s.Empresa.Nombre))
            .ForMember(d => d.CantidadEquipos, o => o.MapFrom(s => s.Equipos.Count))
            .ForMember(d => d.CantidadDocumentos, o => o.MapFrom(s => s.Documentos.Count));
    }
}
