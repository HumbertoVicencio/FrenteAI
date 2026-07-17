using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class ParametroItem
{
    public Guid Id { get; init; }
    public string Nombre { get; init; } = null!;
    public string Descripcion { get; init; } = null!;
    public string Codigo { get; init; } = null!;
}

public partial class ParametrosViewModel : ObservableObject
{
    private readonly AdminApiService _api;
    private List<TaxonomyItemDto> _cacheEquipos = new();
    private List<TaxonomyItemDto> _cacheComponentes = new();
    private List<TaxonomyItemDto> _cacheCategorias = new();

    [ObservableProperty] private string _tabActivo = "equipos";
    [ObservableProperty] private ObservableCollection<ParametroItem> _items = new();
    [ObservableProperty] private string _nuevoNombre = string.Empty;
    [ObservableProperty] private string _placeholderTexto = "Código (ej: CMN-930E)";
    [ObservableProperty] private bool _mostrarPickerEquipo;
    [ObservableProperty] private ObservableCollection<TaxonomyItemDto> _equiposPicker = new();
    [ObservableProperty] private TaxonomyItemDto? _equipoPickerSeleccionado;
    [ObservableProperty] private bool _isBusy;

    private Color _activeBg = Color.FromArgb("#003ec7");
    private Color _inactiveBg = Color.FromArgb("#eaedff");
    private Color _activeText = Color.FromArgb("#ffffff");
    private Color _inactiveText = Color.FromArgb("#131b2e");

    [ObservableProperty] private Color _colorEquipos = Colors.Transparent;
    [ObservableProperty] private Color _colorComponentes = Colors.Transparent;
    [ObservableProperty] private Color _colorSistemas = Colors.Transparent;
    [ObservableProperty] private Color _textoEquipos = Colors.Transparent;
    [ObservableProperty] private Color _textoComponentes = Colors.Transparent;
    [ObservableProperty] private Color _textoSistemas = Colors.Transparent;

    public ParametrosViewModel(AdminApiService api)
    {
        _api = api;
        SeleccionarTab("equipos");
    }

    [RelayCommand]
    private void SeleccionarTab(string tab)
    {
        TabActivo = tab;
        ColorEquipos = tab == "equipos" ? _activeBg : _inactiveBg;
        ColorComponentes = tab == "componentes" ? _activeBg : _inactiveBg;
        ColorSistemas = tab == "sistemas" ? _activeBg : _inactiveBg;
        TextoEquipos = tab == "equipos" ? _activeText : _inactiveText;
        TextoComponentes = tab == "componentes" ? _activeText : _inactiveText;
        TextoSistemas = tab == "sistemas" ? _activeText : _inactiveText;
        MostrarPickerEquipo = tab == "componentes";
        PlaceholderTexto = tab switch
        {
            "equipos" => "Código (ej: CMN-930E)",
            "componentes" => "Código (ej: CMP-AY)",
            _ => "Nombre de la categoría"
        };
        CargarTab();
    }

    [RelayCommand]
    private async Task CargarAsync()
    {
        IsBusy = true;
        try
        {
            _cacheEquipos = await _api.GetEquiposAsync();
            _cacheComponentes = await _api.GetComponentesAsync();
            _cacheCategorias = await _api.GetCategoriasAsync();
        }
        catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
        finally { IsBusy = false; }
        CargarTab();
    }

    private void CargarTab()
    {
        switch (TabActivo)
        {
            case "equipos":
                Items = new ObservableCollection<ParametroItem>(_cacheEquipos.Select(e =>
                    new ParametroItem { Id = e.Id, Nombre = e.Codigo ?? e.Nombre, Descripcion = e.Descripcion ?? "", Codigo = e.Codigo ?? "" }));
                break;
            case "componentes":
                EquiposPicker = new ObservableCollection<TaxonomyItemDto>(_cacheEquipos);
                Items = new ObservableCollection<ParametroItem>(_cacheComponentes.Select(c =>
                    new ParametroItem { Id = c.Id, Nombre = c.Codigo ?? c.Nombre, Descripcion = c.EquipoCodigo ?? "", Codigo = c.Codigo ?? "" }));
                break;
            case "sistemas":
                Items = new ObservableCollection<ParametroItem>(_cacheCategorias.Select(c =>
                    new ParametroItem { Id = c.Id, Nombre = c.Nombre, Descripcion = c.Descripcion ?? "", Codigo = "" }));
                break;
        }
    }

    [RelayCommand]
    private async Task AgregarAsync()
    {
        var nombre = NuevoNombre?.Trim();
        if (string.IsNullOrWhiteSpace(nombre))
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Ingrese un valor.", "OK");
            return;
        }
        IsBusy = true;
        try
        {
            switch (TabActivo)
            {
                case "equipos":
                    await _api.CreateEquipoAsync(nombre, nombre, null);
                    break;
                case "componentes":
                    if (EquipoPickerSeleccionado is null)
                    { await Shell.Current.DisplayAlertAsync("Validación", "Seleccione un equipo.", "OK"); return; }
                    await _api.CreateComponenteAsync(EquipoPickerSeleccionado.Id, nombre, nombre);
                    break;
                case "sistemas":
                    await _api.CreateCategoriaAsync(nombre, null);
                    break;
            }
            NuevoNombre = string.Empty;
            await CargarAsync();
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarAsync(ParametroItem item)
    {
        if (item is null) return;
        var confirm = await Shell.Current.DisplayAlertAsync("Confirmar", $"¿Eliminar \"{item.Nombre}\"?", "Sí", "No");
        if (!confirm) return;
        try
        {
            switch (TabActivo)
            {
                case "equipos": await _api.DeleteEquipoAsync(item.Id); break;
                case "componentes": await _api.DeleteComponenteAsync(item.Id); break;
                case "sistemas": await _api.DeleteCategoriaAsync(item.Id); break;
            }
            await CargarAsync();
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
    }
}
