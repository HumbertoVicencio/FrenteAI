using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.Data;
using DocuMaint.Maui.Models;
using DocuMaint.Maui.Services;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Maui.ViewModels.Worker;

public partial class DocumentLibraryViewModel : ObservableObject
{
    private readonly SecureFileStorageService _fileStorage;
    private readonly DatabaseKeyService _keyService;
    private readonly TempFileManager _tempFileManager;
    private readonly OfflineSyncService _syncService;

    [ObservableProperty]
    private ObservableCollection<DocumentoLocal> _documentos = new();

    [ObservableProperty]
    private ObservableCollection<EquipoLocal> _equipos = new();

    [ObservableProperty]
    private EquipoLocal? _filtroEquipo;

    [ObservableProperty]
    private bool _isBusy;

    [ObservableProperty]
    private string _estadoSync = string.Empty;

    [ObservableProperty]
    private bool _esVistaMosaico = true;

    [ObservableProperty]
    private string _textoToggle = "☰ Lista";

    private string? _ultimoTempAbierto;

    public DocumentLibraryViewModel(
        SecureFileStorageService fileStorage,
        DatabaseKeyService keyService,
        TempFileManager tempFileManager,
        OfflineSyncService syncService)
    {
        _fileStorage = fileStorage;
        _keyService = keyService;
        _tempFileManager = tempFileManager;
        _syncService = syncService;
    }

    [RelayCommand]
    private async Task SincronizarAutomaticamenteAsync()
    {
        try
        {
            var conectado = Connectivity.Current.NetworkAccess == NetworkAccess.Internet;
            var esWifi = Connectivity.Current.ConnectionProfiles.Contains(ConnectionProfile.WiFi);

            if (!conectado)
            {
                EstadoSync = "Sin conexión.";
                return;
            }

            if (esWifi)
            {
                EstadoSync = "WiFi detectado. Sincronizando...";
                await _syncService.SincronizarAsync(forzar: false);
            }
            else
            {
                EstadoSync = "Red móvil: solo metadatos. Toque 'Sincronizar ahora' para PDFs.";
                await _syncService.SincronizarMetadatosAsync();
            }

            await CargarDocumentosAsync();

            var pendientes = Documentos.Count(d => d.PendienteDescarga);
            EstadoSync = pendientes > 0
                ? $"Actualizado. {pendientes} PDF(s) pendientes de descarga."
                : $"Sincronización completa. {Documentos.Count} documento(s).";
        }
        catch (Exception ex)
        {
            EstadoSync = $"Error: {ex.Message}";
            System.Diagnostics.Debug.WriteLine($"SYNC ERROR: {ex}");
        }
    }

    [RelayCommand]
    private async Task SincronizarAhoraAsync()
    {
        IsBusy = true;
        EstadoSync = "Forzando descarga de PDFs...";
        try
        {
            await _syncService.SincronizarAsync(forzar: true);
            await CargarDocumentosAsync();
            EstadoSync = "Sincronización forzada completada.";
        }
        catch (Exception ex)
        {
            EstadoSync = $"Error: {ex.Message}";
        }
        finally { IsBusy = false; }
    }

    [RelayCommand]
    private async Task CargarDocumentosAsync()
    {
        IsBusy = true;
        try
        {
            await using var db = new AppDbContextLocal(_keyService);

            var totalDocs = await db.Documentos.CountAsync();
            var totalCats = await db.Categorias.CountAsync();
            var totalEqs  = await db.Equipos.CountAsync();
            var totalCmps = await db.Componentes.CountAsync();

            System.Diagnostics.Debug.WriteLine(
                $"DB LOCAL: Docs={totalDocs}, Cats={totalCats}, Eqs={totalEqs}, Cmps={totalCmps}");

            if (totalDocs == 0)
            {
                EstadoSync = $"BD vacía (Docs=0, Cats={totalCats}, Eqs={totalEqs}). " +
                             "El sync no persistió o la BD se recreó.";
                Documentos = new ObservableCollection<DocumentoLocal>();
                return;
            }

            var docs = await db.Documentos
                .AsNoTracking()
                .OrderBy(d => d.Titulo)
                .ToListAsync();

            foreach (var d in docs)
                System.Diagnostics.Debug.WriteLine(
                    $"  DOC: {d.Titulo} | CatId={d.CategoriaId} | EqId={d.EquipoId} | v{d.NumeroVersion} | Pend={d.PendienteDescarga}");

            Documentos = new ObservableCollection<DocumentoLocal>(docs);

            if (Equipos.Count == 0)
            {
                var eqs = await db.Equipos.AsNoTracking().OrderBy(e => e.Codigo).ToListAsync();
                Equipos = new ObservableCollection<EquipoLocal>(eqs);
            }

            EstadoSync = $"Cargados {docs.Count} documento(s).";
        }
        catch (Exception ex)
        {
            EstadoSync = $"Error cargando: {ex.Message}";
            System.Diagnostics.Debug.WriteLine($"CargarDocumentos ERROR: {ex}");
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    private async Task AbrirDocumentoAsync(DocumentoLocal doc)
    {
        if (doc is null) return;

        if (doc.PendienteDescarga || string.IsNullOrEmpty(doc.RutaLocalEncriptada))
        {
            await Shell.Current.DisplayAlertAsync(
                "Descarga requerida",
                "El PDF aún no se ha descargado. Presione 'Sinc. ahora' o use el botón de descarga en el documento.",
                "OK");
            return;
        }

        try
        {
            IsBusy = true;
            LimpiarAnteriorTempSiExiste();

            if (!File.Exists(doc.RutaLocalEncriptada))
            {
                await Shell.Current.DisplayAlertAsync("Error",
                    "El archivo PDF no se encuentra en el dispositivo. Sincronice nuevamente.", "OK");
                return;
            }

            var decryptedStream = await _fileStorage.GetDecryptedStreamAsync(doc.RutaLocalEncriptada);

            if (decryptedStream.Length == 0)
            {
                await Shell.Current.DisplayAlertAsync("Error",
                    "El archivo PDF está corrupto (0 bytes). Sincronice nuevamente.", "OK");
                return;
            }

            var tempPath = Path.Combine(FileSystem.CacheDirectory, $"pdf_{Guid.NewGuid():N}.pdf");
            {
                var escritor = File.Create(tempPath);
                try
                {
                    await decryptedStream.CopyToAsync(escritor);
                    await escritor.FlushAsync();
                }
                finally
                {
                    await escritor.DisposeAsync();
                }
            }

            if (!File.Exists(tempPath) || new FileInfo(tempPath).Length == 0)
            {
                await Shell.Current.DisplayAlertAsync("Error",
                    "Error al escribir el archivo temporal.", "OK");
                return;
            }

            // Validar que sea un PDF real
            var header = new byte[5];
            using (var checkStream = File.OpenRead(tempPath))
                await checkStream.ReadAsync(header, 0, 5);

            var esPdf = header[0] == '%' && header[1] == 'P' && header[2] == 'D' && header[3] == 'F' && header[4] == '-';
            var info = new FileInfo(tempPath);
            System.Diagnostics.Debug.WriteLine($"PDF temp: {tempPath} ({info.Length} bytes, header={System.Text.Encoding.ASCII.GetString(header)}, validPDF={esPdf})");

            if (!esPdf)
            {
                File.Delete(tempPath);
                await Shell.Current.DisplayAlertAsync("Error",
                    "El archivo descargado no es un PDF válido. Posible corrupción en la desencriptación.", "OK");
                return;
            }
            System.Diagnostics.Debug.WriteLine($"PDF temp: {tempPath} ({info.Length} bytes)");

            _ultimoTempAbierto = tempPath;
            _tempFileManager.ProgramarLimpieza(tempPath, TimeSpan.FromMinutes(10));

            var tituloEncoded = Uri.EscapeDataString(doc.Titulo);
            var rutaEncoded = Uri.EscapeDataString(tempPath);
            await Shell.Current.GoToAsync(
                $"VisorPdf?ruta={rutaEncoded}&titulo={tituloEncoded}");
        }
        catch (Exception ex)
        {
            await Shell.Current.DisplayAlertAsync("Error", $"No se pudo abrir el documento: {ex.Message}", "OK");
        }
        finally
        {
            IsBusy = false;
        }
    }

    [RelayCommand]
    private async Task DescargarDocumentoAsync(DocumentoLocal doc)
    {
        if (doc is null || !doc.PendienteDescarga) return;

        IsBusy = true;
        EstadoSync = $"Descargando: {doc.Titulo}...";
        try
        {
            await _syncService.SincronizarAsync(forzar: true);
            await CargarDocumentosAsync();
            EstadoSync = "Descarga completada.";
        }
        catch (Exception ex)
        {
            EstadoSync = $"Error: {ex.Message}";
        }
        finally
        {
            IsBusy = false;
        }
    }

    public void LimpiarArchivosTemporales()
    {
        if (_ultimoTempAbierto is not null)
        {
            _tempFileManager.LimpiarAhora(_ultimoTempAbierto);
            _ultimoTempAbierto = null;
        }
    }

    private void LimpiarAnteriorTempSiExiste()
    {
        if (_ultimoTempAbierto is null) return;

        _tempFileManager.LimpiarAhora(_ultimoTempAbierto);
        _ultimoTempAbierto = null;
    }

    [RelayCommand]
    private async Task FiltrarPorEquipoAsync()
    {
        await CargarDocumentosAsync();
    }

    [RelayCommand]
    private void ToggleVista()
    {
        EsVistaMosaico = !EsVistaMosaico;
        TextoToggle = EsVistaMosaico ? "☰ Lista" : "▦ Mosaico";
    }

    [RelayCommand]
    private async Task LimpiarFiltroAsync()
    {
        FiltroEquipo = null;
        await CargarDocumentosAsync();
    }
}
