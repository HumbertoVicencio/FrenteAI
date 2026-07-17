using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class DocumentUploadViewModel : ObservableObject
{
    private readonly AdminApiService _apiService;

    [ObservableProperty]
    private string _titulo = string.Empty;

    [ObservableProperty]
    private string _archivoSeleccionado = "Ningún archivo seleccionado";

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _categorias = new();

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _equipos = new();

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _componentes = new();

    [ObservableProperty]
    private TaxonomyItemDto? _categoriaSeleccionada;

    [ObservableProperty]
    private TaxonomyItemDto? _equipoSeleccionado;

    partial void OnEquipoSeleccionadoChanged(TaxonomyItemDto? value)
    {
        FiltrarComponentesPorEquipo(value);
    }

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _componentesSeleccionados = new();

    [ObservableProperty]
    private bool _esDocumentoCorporativo;

    [ObservableProperty]
    private bool _isBusy;

    private FileResult? _archivoPdf;

    public DocumentUploadViewModel(AdminApiService apiService)
    {
        _apiService = apiService;
    }

    private List<TaxonomyItemDto> _todosLosComponentes = new();

    [RelayCommand]
    private async Task CargarCatalogosAsync()
    {
        IsBusy = true;
        try
        {
            var categorias = await _apiService.GetCategoriasAsync();
            var equipos = await _apiService.GetEquiposAsync();
            _todosLosComponentes = await _apiService.GetComponentesAsync();

            Categorias = new ObservableCollection<TaxonomyItemDto>(categorias);
            Equipos = new ObservableCollection<TaxonomyItemDto>(equipos);
            Componentes = new ObservableCollection<TaxonomyItemDto>();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally
        {
            IsBusy = false;
        }
    }

    private void FiltrarComponentesPorEquipo(TaxonomyItemDto? equipo)
    {
        ComponentesSeleccionados.Clear();

        if (equipo is null)
        {
            Componentes = new ObservableCollection<TaxonomyItemDto>(_todosLosComponentes);
            return;
        }

        var filtrados = _todosLosComponentes
            .Where(c => c.EquipoId == equipo.Id && c.Activo)
            .OrderBy(c => c.Codigo)
            .ToList();

        Componentes = new ObservableCollection<TaxonomyItemDto>(filtrados);

        if (filtrados.Count == 0)
        {
            MainThread.BeginInvokeOnMainThread(async () =>
            {
                try
                {
                    await Shell.Current.DisplayAlertAsync(
                        "Sin componentes",
                        $"El equipo \"{equipo.Codigo}\" no tiene componentes activos registrados.",
                        "OK");
                }
                catch (Exception ex)
                {
                    System.Diagnostics.Debug.WriteLine($"[UploadVM] Alert error: {ex.Message}");
                }
            });
        }
    }

    [RelayCommand]
    private async Task SeleccionarArchivoAsync()
    {
        try
        {
            var result = await FilePicker.Default.PickAsync(new PickOptions
            {
                PickerTitle = "Seleccionar PDF",
                FileTypes = new FilePickerFileType(new Dictionary<DevicePlatform, IEnumerable<string>>
                {
                    { DevicePlatform.iOS, new[] { "com.adobe.pdf" } },
                    { DevicePlatform.Android, new[] { "application/pdf" } }
                })
            });

            if (result is not null)
            {
                _archivoPdf = result;
                ArchivoSeleccionado = result.FileName;
            }
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
    }

    [RelayCommand]
    private void AgregarComponente(TaxonomyItemDto item)
    {
        if (item is not null && !ComponentesSeleccionados.Contains(item))
            ComponentesSeleccionados.Add(item);
    }

    [RelayCommand]
    private void QuitarComponente(TaxonomyItemDto item)
    {
        if (item is not null)
            ComponentesSeleccionados.Remove(item);
    }

    [RelayCommand]
    private async Task SubirDocumentoAsync()
    {
        if (string.IsNullOrWhiteSpace(Titulo))
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Ingrese un título.", "OK");
            return;
        }
        if (_archivoPdf is null)
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Seleccione un archivo PDF.", "OK");
            return;
        }
        if (CategoriaSeleccionada is null)
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Seleccione una categoría.", "OK");
            return;
        }
        if (EquipoSeleccionado is null)
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Seleccione un equipo.", "OK");
            return;
        }

        IsBusy = true;
        try
        {
            await using var stream = await _archivoPdf.OpenReadAsync();

            Guid? faenaId = EsDocumentoCorporativo ? null : _faenaIdActual;

            await _apiService.UploadDocumentoAsync(
                stream,
                _archivoPdf.FileName,
                Titulo,
                CategoriaSeleccionada.Id,
                EquipoSeleccionado.Id,
                ComponentesSeleccionados.Select(c => c.Id).ToList(),
                faenaId);

            await Shell.Current.DisplayAlertAsync("Éxito",
                EsDocumentoCorporativo
                    ? "Documento corporativo subido. Disponible para todas las faenas."
                    : "Documento subido correctamente.",
                "OK");

            Titulo = string.Empty;
            ArchivoSeleccionado = "Ningún archivo seleccionado";
            _archivoPdf = null;
            ComponentesSeleccionados.Clear();
            EsDocumentoCorporativo = false;
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally
        {
            IsBusy = false;
        }
    }

    private Guid? _faenaIdActual;

    public void SetFaenaActual(Guid? faenaId)
    {
        _faenaIdActual = faenaId;
    }
}
