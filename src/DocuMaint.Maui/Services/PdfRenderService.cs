using DocuMaint.Maui.Interfaces;

namespace DocuMaint.Maui.Services;

public class PdfRenderService : IPdfPageRenderService
{
    public Task<List<byte[]>?> RenderPagesAsync(string filePath, CancellationToken ct = default)
    {
#if ANDROID
        return Task.FromResult(RenderizarPaginasAndroid(filePath, ct));
#else
        return Task.FromResult<List<byte[]>?>(null);
#endif
    }

#if ANDROID
    private static List<byte[]>? RenderizarPaginasAndroid(string ruta, CancellationToken ct)
    {
        Android.Graphics.Pdf.PdfRenderer? renderer = null;
        Android.OS.ParcelFileDescriptor? fd = null;

        try
        {
            if (ct.IsCancellationRequested) return null;

            var file = new Java.IO.File(ruta);
            fd = Android.OS.ParcelFileDescriptor.Open(file, Android.OS.ParcelFileMode.ReadOnly);
            renderer = new Android.Graphics.Pdf.PdfRenderer(fd);

            var display = Android.App.Application.Context.Resources?.DisplayMetrics;
            var density = display?.Density ?? 2f;
            var screenW = display?.WidthPixels ?? 1080;
            var pageCount = renderer.PageCount;

            if (pageCount <= 0) return null;

            var result = new List<byte[]>(pageCount);

            for (int i = 0; i < pageCount; i++)
            {
                if (ct.IsCancellationRequested) break;

                var page = renderer.OpenPage(i);
                var targetW = Math.Min(screenW * (int)density, 2000);
                var scale = (float)targetW / page.Width;
                var w = targetW;
                var h = (int)(page.Height * scale);

                var bmp = Android.Graphics.Bitmap.CreateBitmap(w, h, Android.Graphics.Bitmap.Config.Argb8888!);
                var canvas = new Android.Graphics.Canvas(bmp);
                canvas.DrawColor(Android.Graphics.Color.White);
                page.Render(bmp, null, null, Android.Graphics.Pdf.PdfRenderMode.ForDisplay!);
                canvas.Dispose();
                page.Close();

                using var ms = new MemoryStream();
                bmp.Compress(Android.Graphics.Bitmap.CompressFormat.Png!, 85, ms);
                result.Add(ms.ToArray());
                bmp.Recycle();
            }

            ct.ThrowIfCancellationRequested();
            return result;
        }
        catch (OperationCanceledException)
        {
            System.Diagnostics.Debug.WriteLine("[PdfRender] Cancelado");
            return null;
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"[PdfRender] Error: {ex}");
            return null;
        }
        finally
        {
            try { renderer?.Close(); } catch { }
            try { fd?.Close(); } catch { }
        }
    }
#endif
}
