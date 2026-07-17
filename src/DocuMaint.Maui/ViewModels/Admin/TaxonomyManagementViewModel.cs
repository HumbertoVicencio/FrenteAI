using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class TaxonomyManagementViewModel : ObservableObject
{
    private readonly AdminApiService _apiService;

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _categorias = new();

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _equipos = new();

    [ObservableProperty]
    private ObservableCollection<TaxonomyItemDto> _componentes = new();

    [ObservableProperty]
    private bool _isBusy;
    [ObservableProperty]
    private int _tabSeleccionada;

    [ObservableProperty]
    private string _nuevoNombre = string.Empty;
    [ObservableProperty]
    private string _nuevaDescripcion = string.Empty;
    [ObservableProperty]
    private string _nuevoCodigo = string.Empty;
    [ObservableProperty]
    private string _nuevaUbicacion = string.Empty;

    [ObservableProperty]
    private TaxonomyItemDto? _equipoPadreSeleccionado;

    public TaxonomyManagementViewModel(AdminApiService apiService)
    {
        _apiService = apiService;
    }

    [RelayCommand]
    private async Task CargarTodoAsync()
    {
        IsBusy = true;
        try
        {
            var categoriasTask = _apiService.GetCategoriasAsync();
            var equiposTask = _apiService.GetEquiposAsync();
            var componentesTask = _apiService.GetComponentesAsync();

            await Task.WhenAll(categoriasTask, equiposTask, componentesTask);

            Categorias = new ObservableCollection<TaxonomyItemDto>(await categoriasTask);
            Equipos = new ObservableCollection<TaxonomyItemDto>(await equiposTask);
            Componentes = new ObservableCollection<TaxonomyItemDto>(await componentesTask);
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

    [RelayCommand]
    private async Task CrearCategoriaAsync()
    {
        if (string.IsNullOrWhiteSpace(NuevoNombre)) return;
        IsBusy = true;
        try
        {
            var item = await _apiService.CreateCategoriaAsync(NuevoNombre, NuevaDescripcion);
            Categorias.Add(item);
            NuevoNombre = string.Empty;
            NuevaDescripcion = string.Empty;
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EditarCategoriaAsync(TaxonomyItemDto item)
    {
        var nombre = await Shell.Current.DisplayPromptAsync("Editar", "Nuevo nombre:", initialValue: item.Nombre);
        if (string.IsNullOrWhiteSpace(nombre)) return;

        IsBusy = true;
        try
        {
            await _apiService.UpdateCategoriaAsync(item.Id, nombre, item.Descripcion);
            item = item with { }; // refresh
            await CargarTodoAsync();
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarCategoriaAsync(TaxonomyItemDto item)
    {
        var ok = await Shell.Current.DisplayAlertAsync("Confirmar", $"¿Eliminar \"{item.Nombre}\"?", "Eliminar", "Cancelar");
        if (!ok) return;

        IsBusy = true;
        try
        {
            await _apiService.DeleteCategoriaAsync(item.Id);
            Categorias.Remove(item);
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task CrearEquipoAsync()
    {
        if (string.IsNullOrWhiteSpace(NuevoCodigo) || string.IsNullOrWhiteSpace(NuevoNombre)) return;
        IsBusy = true;
        try
        {
            var item = await _apiService.CreateEquipoAsync(NuevoCodigo, NuevoNombre, NuevaUbicacion);
            Equipos.Add(item);
            NuevoCodigo = string.Empty;
            NuevoNombre = string.Empty;
            NuevaUbicacion = string.Empty;
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EditarEquipoAsync(TaxonomyItemDto item)
    {
        var nombre = await Shell.Current.DisplayPromptAsync("Editar", "Nombre:", initialValue: item.Nombre);
        if (string.IsNullOrWhiteSpace(nombre)) return;
        var codigo = await Shell.Current.DisplayPromptAsync("Editar", "Código:", initialValue: item.Codigo);
        if (string.IsNullOrWhiteSpace(codigo)) return;

        IsBusy = true;
        try
        {
            await _apiService.UpdateEquipoAsync(item.Id, codigo, nombre, item.Ubicacion);
            await CargarTodoAsync();
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarEquipoAsync(TaxonomyItemDto item)
    {
        var ok = await Shell.Current.DisplayAlertAsync("Confirmar", $"¿Eliminar \"{item.Nombre}\"?", "Eliminar", "Cancelar");
        if (!ok) return;
        IsBusy = true;
        try
        {
            await _apiService.DeleteEquipoAsync(item.Id);
            Equipos.Remove(item);
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task CrearComponenteAsync()
    {
        if (EquipoPadreSeleccionado is null || string.IsNullOrWhiteSpace(NuevoCodigo) || string.IsNullOrWhiteSpace(NuevoNombre))
        {
            await Shell.Current.DisplayAlertAsync("Atención", "Seleccione un equipo y complete código/nombre.", "OK");
            return;
        }
        IsBusy = true;
        try
        {
            var item = await _apiService.CreateComponenteAsync(EquipoPadreSeleccionado.Id, NuevoCodigo, NuevoNombre);
            Componentes.Add(item);
            NuevoCodigo = string.Empty;
            NuevoNombre = string.Empty;
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EditarComponenteAsync(TaxonomyItemDto item)
    {
        var nombre = await Shell.Current.DisplayPromptAsync("Editar", "Nombre:", initialValue: item.Nombre);
        if (string.IsNullOrWhiteSpace(nombre)) return;
        var codigo = await Shell.Current.DisplayPromptAsync("Editar", "Código:", initialValue: item.Codigo);
        if (string.IsNullOrWhiteSpace(codigo)) return;

        IsBusy = true;
        try
        {
            await _apiService.UpdateComponenteAsync(item.Id, codigo, nombre);
            await CargarTodoAsync();
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task EliminarComponenteAsync(TaxonomyItemDto item)
    {
        var ok = await Shell.Current.DisplayAlertAsync("Confirmar", $"¿Eliminar \"{item.Nombre}\"?", "Eliminar", "Cancelar");
        if (!ok) return;
        IsBusy = true;
        try
        {
            await _apiService.DeleteComponenteAsync(item.Id);
            Componentes.Remove(item);
        }
        catch (Exception ex) { await Shell.Current.DisplayAlertAsync("Error", ex.Message, "OK"); }
        finally { IsBusy = false; }
    }
}
