using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class ComponentesViewModel : ObservableObject
{
    private readonly AdminApiService _api;

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _componentes = new();

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _equiposPadre = new();

    [ObservableProperty]
    private TaxonomyItemDto? _equipoPadreSeleccionado;

    [ObservableProperty]
    private string _nombreNuevoComponente = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    public ComponentesViewModel(AdminApiService api)
    {
        _api = api;
    }

    [RelayCommand]
    private async Task CargarComponentesAsync()
    {
        IsBusy = true;
        try
        {
            var componentes = await _api.GetComponentesAsync();
            var equipos = await _api.GetEquiposAsync();

            Componentes = new ObservableCollection<TaxonomyItemDto>(componentes);
            EquiposPadre = new ObservableCollection<TaxonomyItemDto>(equipos);
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task AgregarComponenteAsync()
    {
        var codigo = NombreNuevoComponente?.Trim();
        if (string.IsNullOrWhiteSpace(codigo))
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Ingrese el código del componente.", "OK");
            return;
        }
        if (EquipoPadreSeleccionado is null)
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Seleccione un equipo padre.", "OK");
            return;
        }

        IsBusy = true;
        try
        {
            await _api.CreateComponenteAsync(EquipoPadreSeleccionado.Id, codigo, codigo);
            NombreNuevoComponente = string.Empty;
            await CargarComponentesAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarComponenteAsync(TaxonomyItemDto item)
    {
        if (item is null) return;
        bool confirm = await Shell.Current.DisplayAlertAsync(
            "Confirmar", $"¿Eliminar componente \"{item.Codigo}\"?", "Sí", "No");
        if (!confirm) return;

        try
        {
            await _api.DeleteComponenteAsync(item.Id);
            await CargarComponentesAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
    }
}
