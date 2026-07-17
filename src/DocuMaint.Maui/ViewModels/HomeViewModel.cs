using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels;

public partial class FiltroItem
{
    public string Nombre { get; init; } = null!;
    public Color ColorFondo { get; init; } = null!;
    public Color ColorTexto { get; init; } = null!;
}

public partial class DocumentoItem
{
    public string Icono { get; init; } = "📄";
    public string Titulo { get; init; } = null!;
    public string Equipo { get; init; } = null!;
    public string Version { get; init; } = null!;

    public static DocumentoItem FromDto(AdminDocumentoItemDto dto) => new()
    {
        Icono = "📄",
        Titulo = dto.Titulo,
        Equipo = dto.EquipoNombre,
        Version = $"v{dto.NumeroVersion}"
    };
}

public partial class HomeViewModel : ObservableObject
{
    private readonly AdminApiService _api;

    [ObservableProperty]
    private string _inicialesUsuario = "LA";

    [ObservableProperty]
    private string _nombreUsuario = "Admin Lumina";

    [ObservableProperty]
    private string _busqueda = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    [ObservableProperty]
    private ObservableCollection<FiltroItem> _filtros = new()
    {
        new FiltroItem { Nombre = "Todos", ColorFondo = Color.FromArgb("#1E76FF"), ColorTexto = Color.FromArgb("#FFFFFF") },
        new FiltroItem { Nombre = "Mantenimiento", ColorFondo = Color.FromArgb("#101726"), ColorTexto = Color.FromArgb("#D1D5DB") },
        new FiltroItem { Nombre = "Eléctrico", ColorFondo = Color.FromArgb("#101726"), ColorTexto = Color.FromArgb("#D1D5DB") },
        new FiltroItem { Nombre = "Seguridad", ColorFondo = Color.FromArgb("#101726"), ColorTexto = Color.FromArgb("#D1D5DB") },
    };

    [ObservableProperty]
    private ObservableCollection<DocumentoItem> _documentos = new();

    public HomeViewModel(AdminApiService api)
    {
        _api = api;
    }

    [RelayCommand]
    private async Task CargarDocumentosAsync()
    {
        if (IsBusy) return;
        IsBusy = true;
        try
        {
            var dtos = await _api.GetDocumentosResumenHomeAsync();
            var items = dtos.Select(DocumentoItem.FromDto).ToList();
            Documentos = new ObservableCollection<DocumentoItem>(items);
            Console.WriteLine($"HomeView: {items.Count} documentos cargados");
        }
        catch (Exception ex)
        {
            Console.WriteLine($"HomeView Error: {ex.Message}");
        }
        finally { IsBusy = false; }
    }
}
