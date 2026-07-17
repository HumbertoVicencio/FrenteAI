using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class CategoriasViewModel : ObservableObject
{
    private readonly AdminApiService _api;

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _categorias = new();

    [ObservableProperty]
    private string _nombreNuevaCategoria = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    public CategoriasViewModel(AdminApiService api)
    {
        _api = api;
    }

    [RelayCommand]
    private async Task CargarCategoriasAsync()
    {
        IsBusy = true;
        try
        {
            var items = await _api.GetCategoriasAsync();
            Categorias = new ObservableCollection<TaxonomyItemDto>(items);
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task AgregarCategoriaAsync()
    {
        var nombre = NombreNuevaCategoria?.Trim();
        if (string.IsNullOrWhiteSpace(nombre))
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Ingrese el nombre de la categoría.", "OK");
            return;
        }

        IsBusy = true;
        try
        {
            await _api.CreateCategoriaAsync(nombre, null);
            NombreNuevaCategoria = string.Empty;
            await CargarCategoriasAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarCategoriaAsync(TaxonomyItemDto item)
    {
        if (item is null) return;
        bool confirm = await Shell.Current.DisplayAlertAsync(
            "Confirmar", $"¿Eliminar categoría \"{item.Nombre}\"?", "Sí", "No");
        if (!confirm) return;

        try
        {
            await _api.DeleteCategoriaAsync(item.Id);
            await CargarCategoriasAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
    }
}
