using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Validator;

public partial class ValidatorDashboardViewModel : ObservableObject
{
    private readonly ValidatorApiService _apiService;

    [ObservableProperty]
    private ObservableCollection<PendingDocItemDto> _pendientes = new();

    [ObservableProperty]
    private bool _isBusy;

    public ValidatorDashboardViewModel(ValidatorApiService apiService)
    {
        _apiService = apiService;
    }

    [RelayCommand]
    private async Task CargarPendientesAsync()
    {
        IsBusy = true;
        try
        {
            var items = await _apiService.GetPendientesAsync();
            Pendientes = new ObservableCollection<PendingDocItemDto>(items);
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", $"No se pudo cargar: {ex.Message}", "OK");
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    private async Task AprobarAsync(PendingDocItemDto item)
    {
        if (item is null) return;

        var confirmar = await Shell.Current.DisplayAlertAsync(
            "Confirmar", $"¿Aprobar \"{item.Titulo}\" (v{item.NumeroVersion})?", "Aprobar", "Cancelar");

        if (!confirmar) return;

        IsBusy = true;
        try
        {
            await _apiService.AprobarAsync(item.VersionId, null);
            Pendientes.Remove(item);
            await Shell.Current.DisplayAlertAsync("Éxito", "Documento aprobado. Se iniciará la vectorización.", "OK");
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
    private async Task RechazarAsync(PendingDocItemDto item)
    {
        if (item is null) return;

        var motivo = await Shell.Current.DisplayPromptAsync(
            "Rechazar documento",
            $"Motivo del rechazo para \"{item.Titulo}\":",
            "Rechazar", "Cancelar",
            placeholder: "Describa el motivo...");

        if (string.IsNullOrWhiteSpace(motivo)) return;

        IsBusy = true;
        try
        {
            await _apiService.RechazarAsync(item.VersionId, motivo);
            Pendientes.Remove(item);
            await Shell.Current.DisplayAlertAsync("Éxito", "Documento rechazado.", "OK");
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
}
