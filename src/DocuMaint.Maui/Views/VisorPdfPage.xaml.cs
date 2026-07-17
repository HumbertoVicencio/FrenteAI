using System.Threading;
using DocuMaint.Maui.Interfaces;
using DocuMaint.Maui.ViewModels;

namespace DocuMaint.Maui.Views;

public partial class VisorPdfPage : ContentPage
{
    private readonly VisorPdfViewModel _viewModel;
    private readonly IPdfPageRenderService _pdfRender;
    private CancellationTokenSource? _cts;
    private string? _rutaTempStream;

    public VisorPdfPage(VisorPdfViewModel viewModel, IPdfPageRenderService pdfRender)
    {
        InitializeComponent();
        _viewModel = viewModel;
        _pdfRender = pdfRender;
        BindingContext = viewModel;
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        _cts = new CancellationTokenSource();
        var ct = _cts.Token;

        try
        {
            var ruta = await ResolverRuta();
            if (string.IsNullOrEmpty(ruta) || !File.Exists(ruta) || new FileInfo(ruta).Length == 0)
                return;

            _viewModel.IsBusy = true;

            var pngPages = await Task.Run(() => _pdfRender.RenderPagesAsync(ruta, ct), ct);
            if (ct.IsCancellationRequested || pngPages is null || pngPages.Count == 0)
                return;

            PagesContainer.Children.Clear();
            for (int i = 0; i < pngPages.Count; i++)
            {
                if (ct.IsCancellationRequested) break;
                var pageData = pngPages[i];
                if (pageData.Length == 0) continue;

                var img = new Image
                {
                    HorizontalOptions = LayoutOptions.Fill,
                    VerticalOptions = LayoutOptions.Start,
                    Aspect = Aspect.AspectFit,
                    Margin = new Thickness(0, 0, 0, 10)
                };
                img.Source = ImageSource.FromStream(() => new MemoryStream(pageData));
                PagesContainer.Children.Add(img);
            }
        }
        finally { _viewModel.IsBusy = false; }
    }

    protected override void OnDisappearing()
    {
        try { _cts?.Cancel(); } catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
        try { _cts?.Dispose(); } catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
        _cts = null;
        _viewModel.DisposePdfStream();
        EliminarArchivoTemporal();
        LimpiarTempStream();
        base.OnDisappearing();
    }

    private async Task<string?> ResolverRuta()
    {
        if (_viewModel.PdfStream is not null)
        {
            return await VolcarStreamATemporalAsync(_viewModel.PdfStream);
        }
        return _viewModel.RutaArchivo;
    }

    private async Task<string?> VolcarStreamATemporalAsync(Stream pdfStream)
    {
        var tempPath = Path.Combine(FileSystem.CacheDirectory, $"pdf_stream_{Guid.NewGuid():N}.pdf");
        var escritor = File.Create(tempPath);
        try
        {
            await pdfStream.CopyToAsync(escritor);
            await escritor.FlushAsync();
            _rutaTempStream = tempPath;
            return tempPath;
        }
        catch
        {
            try { File.Delete(tempPath); } catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
            return null;
        }
        finally { await escritor.DisposeAsync(); }
    }

    private void EliminarArchivoTemporal()
    {
        try
        {
            var ruta = _viewModel.RutaArchivo;
            if (!string.IsNullOrEmpty(ruta) && File.Exists(ruta))
                File.Delete(ruta);
        }
        catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
    }

    private void LimpiarTempStream()
    {
        try
        {
            if (_rutaTempStream is not null && File.Exists(_rutaTempStream))
                File.Delete(_rutaTempStream);
        }
        catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
        finally { _rutaTempStream = null; }
    }
}
