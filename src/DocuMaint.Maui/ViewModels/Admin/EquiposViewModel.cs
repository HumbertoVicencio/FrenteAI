using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class EquiposViewModel : ObservableObject
{
    private readonly AdminApiService _api;

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _equipos = new();

    [ObservableProperty]
    private string _nombreNuevoEquipo = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    public EquiposViewModel(AdminApiService api)
    {
        _api = api;
    }

    [RelayCommand]
    private async Task CargarEquiposAsync()
    {
        IsBusy = true;
        try
        {
            var items = await _api.GetEquiposAsync();
            if (items.Count > 0)
                Console.WriteLine($"MAUI Equipos recibidos: primero={items[0].Nombre}, desc={items[0].Descripcion}, activo={items[0].Activo}");
            Equipos = new ObservableCollection<TaxonomyItemDto>(items);
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task AgregarEquipoAsync()
    {
        var codigo = NombreNuevoEquipo?.Trim();
        if (string.IsNullOrWhiteSpace(codigo))
        {
            await Shell.Current.DisplayAlertAsync("Validación", "Ingrese el código del equipo.", "OK");
            return;
        }

        IsBusy = true;
        try
        {
            await _api.CreateEquipoAsync(codigo, codigo, null);
            NombreNuevoEquipo = string.Empty;
            await CargarEquiposAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarEquipoAsync(TaxonomyItemDto item)
    {
        if (item is null) return;
        bool confirm = await Shell.Current.DisplayAlertAsync(
            "Confirmar", $"¿Eliminar equipo \"{item.Codigo}\"?", "Sí", "No");
        if (!confirm) return;

        try
        {
            await _api.DeleteEquipoAsync(item.Id);
            await CargarEquiposAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK");
        }
    }
}
