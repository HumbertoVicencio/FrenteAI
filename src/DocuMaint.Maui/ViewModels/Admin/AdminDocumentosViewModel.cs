using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Services;

namespace DocuMaint.Maui.ViewModels.Admin;

public partial class AdminDocumentoItem
{
    public Guid Id { get; init; }
    public Guid VersionId { get; init; }
    public string Titulo { get; init; } = null!;
    public string EquipoNombre { get; init; } = null!;
    public string Componentes { get; init; } = null!;
    public string Version { get; init; } = null!;
    public string Fecha { get; init; } = null!;
    public string Estado { get; init; } = null!;

    public static AdminDocumentoItem FromDto(AdminDocumentoItemDto dto) => new()
    {
        Id = dto.Id,
        VersionId = dto.VersionId,
        Titulo = dto.Titulo,
        EquipoNombre = dto.EquipoNombre,
        Componentes = dto.ComponenteNombres,
        Version = $"v{dto.NumeroVersion}",
        Fecha = dto.FechaSubida.ToString("dd/MM/yyyy"),
        Estado = dto.Estado
    };
}

public partial class AdminDocumentosViewModel : ObservableObject
{
    private readonly AdminApiService _adminApi;

    [ObservableProperty]
    private ObservableCollection<AdminDocumentoItem> _documentos = new();

    public AdminDocumentosViewModel(AdminApiService adminApi)
    {
        _adminApi = adminApi;
    }

    [RelayCommand]
    private async Task CargarAsync()
    {
        try
        {
            var dtos = await _adminApi.GetDocumentosAdminAsync();
            var items = dtos.Select(AdminDocumentoItem.FromDto).ToList();
            Documentos = new ObservableCollection<AdminDocumentoItem>(items);
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"[AdminDocs] Error: {ex}");
            await Shell.Current.DisplayAlertAsync("Error", $"No se pudo cargar: {ex.Message}", "OK");
        }
    }

    [RelayCommand]
    private async Task MarcarObsoletoAsync(Guid id)
    {
        try
        {
            bool confirm = await Shell.Current.DisplayAlertAsync(
                "Confirmar", "¿Dar de baja este documento del motor RAG?", "Sí", "No");
            if (!confirm) return;

            await _adminApi.MarcarDocumentoObsoletoAsync(id);
            await CargarAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", $"Error: {ex.Message}", "OK");
        }
    }

    [RelayCommand]
    private async Task ReactivarAsync(Guid id)
    {
        try
        {
            bool confirm = await Shell.Current.DisplayAlertAsync(
                "Confirmar", "¿Estás seguro que deseas reactivar este documento?", "Sí", "No");
            if (!confirm) return;

            await _adminApi.ReactivarDocumentoAsync(id);
            await CargarAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", $"Error: {ex.Message}", "OK");
        }
    }

    [RelayCommand]
    private async Task AprobarVersionAsync(Guid id)
    {
        try
        {
            var doc = Documentos.FirstOrDefault(d => d.Id == id);
            if (doc is null) return;

            bool confirm = await Shell.Current.DisplayAlertAsync(
                "Aprobar", $"¿Aprobar versión de \"{doc.Titulo}\"?", "Sí", "No");
            if (!confirm) return;

            await _adminApi.AprobarVersionAsync(doc.VersionId);
            await Shell.Current.DisplayAlertAsync("Éxito", "Versión aprobada.", "OK");
            await CargarAsync();
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error",
                $"Error al aprobar: {ex.Message}", "OK");
        }
    }

    [RelayCommand]
    private async Task VersionarAsync(Guid id)
    {
        try
        {
            var fileResult = await MainThread.InvokeOnMainThreadAsync(async () =>
            {
                try
                {
                    return await FilePicker.Default.PickAsync(new PickOptions
                    {
                        PickerTitle = "Selecciona la nueva versión del PDF",
                        FileTypes = new FilePickerFileType(new Dictionary<DevicePlatform, IEnumerable<string>>
                        {
                            { DevicePlatform.iOS, new[] { "com.adobe.pdf" } },
                            { DevicePlatform.Android, new[] { "application/pdf" } },
                            { DevicePlatform.WinUI, new[] { ".pdf" } }
                        })
                    });
                }
                catch (Exception pickerEx)
                {
                    Console.WriteLine($"[Versionar] Error en FilePicker: {pickerEx}");
                    return null;
                }
            });

            if (fileResult is null) return;

            var doc = Documentos.FirstOrDefault(d => d.Id == id);
            if (doc is null) return;

            Console.WriteLine($"[Versionar] Archivo seleccionado: {fileResult.FileName} ({fileResult.ContentType})");

            using var stream = await fileResult.OpenReadAsync();

            await _adminApi.SubirNuevaVersionAsync(
                stream, fileResult.FileName, id,
                doc.Titulo, Guid.Empty, Guid.Empty, new List<Guid>());

            await Shell.Current.DisplayAlertAsync("Éxito",
                $"Nueva versión del documento \"{doc.Titulo}\" subida correctamente.", "OK");
            await CargarAsync();
        }
        catch (Exception ex)
        {
            Console.WriteLine($"[Versionar] Error: {ex}");
            await Shell.Current.DisplayAlertAsync("Error",
                $"Error al versionar: {ex.Message}", "OK");
        }
    }
}
