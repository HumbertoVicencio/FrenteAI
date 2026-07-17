using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.Interfaces;
using DocuMaint.Maui.Services;
using Microsoft.Maui;

namespace DocuMaint.Maui.ViewModels;

public partial class LoginViewModel : ObservableObject
{
    private readonly AuthService _authService;
    private readonly IAuthTokenProvider _tokenProvider;
    private readonly DatabaseKeyService _keyService;

    [ObservableProperty]
    private string _email = string.Empty;

    [ObservableProperty]
    private string _password = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    [ObservableProperty]
    private string _errorMessage = string.Empty;

    public LoginViewModel(
        AuthService authService,
        IAuthTokenProvider tokenProvider,
        DatabaseKeyService keyService)
    {
        _authService = authService;
        _tokenProvider = tokenProvider;
        _keyService = keyService;
    }

    [RelayCommand]
    private async Task LoginAsync()
    {
        if (string.IsNullOrWhiteSpace(Email) || string.IsNullOrWhiteSpace(Password))
        {
            ErrorMessage = "Ingrese email y contraseña.";
            return;
        }

        IsBusy = true;
        ErrorMessage = string.Empty;

        try
        {
            var result = await _authService.LoginAsync(Email.Trim(), Password);

            if (result.RequirePasswordChange)
            {
                await Shell.Current.GoToAsync(
                    $"ChangePassword?usuarioId={result.UsuarioId}");
                return;
            }

            if (string.IsNullOrEmpty(result.Token))
            {
                ErrorMessage = "Error al iniciar sesión. Intente nuevamente.";
                return;
            }

            await _tokenProvider.SaveTokenAsync(result.Token);

            await _keyService.InitializeAsync();

            if (result.Faenas is { Count: 1 })
            {
                var f = result.Faenas[0];
                Preferences.Default.Set("CurrentFaenaId", f.FaenaId.ToString());
                Console.WriteLine($"MAUI Login: auto-seleccionada faena \"{f.Nombre}\" ({f.FaenaId})");
            }
            else if (result.Faenas is { Count: > 1 })
            {
                var mapaFaenas = result.Faenas
                    .ToDictionary(f => $"{f.Nombre} ({f.Rol})", f => f.FaenaId);

                var seleccion = await Shell.Current.DisplayActionSheetAsync(
                    "Seleccione una faena", "Cancelar", null,
                    mapaFaenas.Keys.ToArray());

                if (string.IsNullOrEmpty(seleccion) || seleccion == "Cancelar")
                {
                    ErrorMessage = "Debe seleccionar una faena para continuar.";
                    return;
                }

                if (mapaFaenas.TryGetValue(seleccion, out var faenaId))
                {
                    Preferences.Default.Set("CurrentFaenaId", faenaId.ToString());
                    Console.WriteLine($"MAUI Login: seleccionada faena \"{seleccion}\" ({faenaId})");
                }
            }

            if (Shell.Current is AppShell shell)
                await shell.ConfigurarRolesAsync();

            await Shell.Current.GoToAsync("//inicio/home");
        }
        catch (HttpRequestException ex)
        {
            ErrorMessage = $"Conexión rechazada: {ex.Message}";
            System.Diagnostics.Debug.WriteLine($"LOGIN ERROR: {ex}");
            if (ex.InnerException is not null)
                ErrorMessage += $"\nInner: {ex.InnerException.Message}";
        }
        catch (TaskCanceledException)
        {
            ErrorMessage = "Tiempo de espera agotado. Verifique que la API esté corriendo.";
        }
        catch (Exception ex)
        {
            ErrorMessage = ex.InnerException?.Message ?? ex.Message;
            System.Diagnostics.Debug.WriteLine($"LOGIN ERROR: {ex}");
            if (ex.InnerException is not null)
                System.Diagnostics.Debug.WriteLine($"LOGIN INNER: {ex.InnerException}");
            if (ex.InnerException?.InnerException is not null)
                System.Diagnostics.Debug.WriteLine($"LOGIN INNER.INNER: {ex.InnerException.InnerException}");
        }
        finally
        {
            IsBusy = false;
        }
    }
}
