using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels;

[QueryProperty(nameof(UsuarioId), "usuarioId")]
public partial class ChangePasswordViewModel : ObservableObject
{
    private readonly AuthService _authService;

    [ObservableProperty]
    private Guid _usuarioId;

    [ObservableProperty]
    private string _nuevaPassword = string.Empty;

    [ObservableProperty]
    private string _confirmarPassword = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    [ObservableProperty]
    private string _errorMessage = string.Empty;

    public ChangePasswordViewModel(AuthService authService)
    {
        _authService = authService;
    }

    [RelayCommand]
    private async Task CambiarPasswordAsync()
    {
        if (string.IsNullOrWhiteSpace(NuevaPassword))
        {
            ErrorMessage = "Ingrese la nueva contraseña.";
            return;
        }

        if (NuevaPassword.Length < 8)
        {
            ErrorMessage = "La contraseña debe tener al menos 8 caracteres.";
            return;
        }

        if (NuevaPassword != ConfirmarPassword)
        {
            ErrorMessage = "Las contraseñas no coinciden.";
            return;
        }

        IsBusy = true;
        ErrorMessage = string.Empty;

        try
        {
            await _authService.ChangePasswordAsync(UsuarioId, NuevaPassword);

            await Shell.Current.DisplayAlertAsync("Éxito",
                "Contraseña actualizada. Inicie sesión con su nueva clave.", "OK");

            await Shell.Current.GoToAsync("..");
        }
        catch (Exception ex)
        {
            ErrorMessage = $"Error: {ex.Message}";
        }
        finally
        {
            IsBusy = false;
        }
    }
}
