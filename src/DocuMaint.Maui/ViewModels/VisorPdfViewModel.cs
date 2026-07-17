using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;

namespace DocuMaint.Maui.ViewModels;

[QueryProperty(nameof(RutaArchivo), "ruta")]
[QueryProperty(nameof(TituloDocumento), "titulo")]
public partial class VisorPdfViewModel : ObservableObject
{
    [ObservableProperty]
    private string _rutaArchivo = string.Empty;

    [ObservableProperty]
    private string _tituloDocumento = "Documento";

    [ObservableProperty]
    private bool _isBusy;

    public Stream? PdfStream { get; set; }

    [RelayCommand]
    private async Task CerrarAsync() => await Shell.Current.GoToAsync("..");

    public void DisposePdfStream()
    {
        if (PdfStream is null) return;
        PdfStream.Dispose();
        PdfStream = null;
    }
}
