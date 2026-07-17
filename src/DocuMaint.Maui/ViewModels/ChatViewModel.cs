using System.Collections.ObjectModel;
using CommunityToolkit.Mvvm.ComponentModel;
using CommunityToolkit.Mvvm.Input;
using DocuMaint.Maui.Data;
using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.Models;
using DocuMaint.Maui.Models.Chat;
using DocuMaint.Maui.Services;
using Microsoft.EntityFrameworkCore;

namespace DocuMaint.Maui.ViewModels;

public partial class ChatViewModel : ObservableObject
{
    private readonly AiChatService _aiChatService;
    private readonly DatabaseKeyService _keyService;
    private readonly AdminApiService _adminApi;

    [ObservableProperty]
    private ObservableCollection<EquipoLocal> _equipos = new();

    [ObservableProperty]
    private ObservableCollection<ComponenteLocal> _componentesFiltrados = new();

    [ObservableProperty]
    private ObservableCollection<ChatMessage> _mensajes = new();

    [ObservableProperty]
    private EquipoLocal? _equipoSeleccionado;

    [ObservableProperty]
    private ComponenteLocal? _componenteSeleccionado;

    [ObservableProperty]
    private string _mensajeTexto = string.Empty;

    [ObservableProperty]
    private bool _isBusy;

    [ObservableProperty]
    private bool _sinConexion;

    [ObservableProperty]
    private string _statusConexion = string.Empty;

    public ChatViewModel(AiChatService aiChatService, DatabaseKeyService keyService,
        AdminApiService adminApi)
    {
        _aiChatService = aiChatService;
        _keyService = keyService;
        _adminApi = adminApi;
    }

    [RelayCommand]
    private async Task CargarDatosAsync()
    {
        IsBusy = true;
        try
        {
            await using var db = new AppDbContextLocal(_keyService);
            await SincronizarEquiposDesdeApiAsync(db);
            var equipos = await db.Equipos.AsNoTracking().OrderBy(e => e.Codigo).ToListAsync();
            Equipos = new ObservableCollection<EquipoLocal>(equipos);
        }
        finally { IsBusy = false; }
    }

    private async Task SincronizarEquiposDesdeApiAsync(AppDbContextLocal db)
    {
        try
        {
            var equiposApi = await _adminApi.GetEquiposAsync();
            foreach (var eq in equiposApi)
            {
                var existente = await db.Equipos.FirstOrDefaultAsync(e => e.Codigo == eq.Codigo);
                if (existente is null)
                    db.Equipos.Add(new EquipoLocal { Id = eq.Id, Codigo = eq.Codigo!, Nombre = eq.Nombre });
                else if (existente.Id != eq.Id)
                { existente.Id = eq.Id; existente.Nombre = eq.Nombre; }
            }
            var componentesApi = await _adminApi.GetComponentesAsync();
            foreach (var cmp in componentesApi)
            {
                if (!await db.Componentes.AnyAsync(c => c.Id == cmp.Id))
                    db.Componentes.Add(new ComponenteLocal { Id = cmp.Id, Codigo = cmp.Codigo!, Nombre = cmp.Nombre, EquipoId = cmp.EquipoId ?? Guid.Empty });
            }
            await db.SaveChangesAsync();
        }
        catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"[{0}] Silent error: {1}", ex.GetType().Name, ex.Message); }
    }

    partial void OnEquipoSeleccionadoChanged(EquipoLocal? value)
    {
        ComponenteSeleccionado = null;
        _ = FiltrarComponentesAsync(value);
        LimpiarChat();
    }

    partial void OnComponenteSeleccionadoChanged(ComponenteLocal? value) => LimpiarChat();

    private async Task FiltrarComponentesAsync(EquipoLocal? equipo)
    {
        if (equipo is null) { ComponentesFiltrados = new ObservableCollection<ComponenteLocal>(); return; }
        await using var db = new AppDbContextLocal(_keyService);
        var componentes = await db.Componentes.AsNoTracking().Where(c => c.EquipoId == equipo.Id).OrderBy(c => c.Codigo).ToListAsync();
        ComponentesFiltrados = new ObservableCollection<ComponenteLocal>(componentes);
    }

    [RelayCommand]
    private async Task EnviarMensajeAsync()
    {
        var texto = MensajeTexto?.Trim();
        if (string.IsNullOrWhiteSpace(texto)) return;
        if (EquipoSeleccionado is null) { Mensajes.Add(ChatMessage.CreateError("Seleccione un equipo.")); return; }
        if (!EstaConectado()) { SinConexion = true; StatusConexion = "Sin conexión."; return; }
        SinConexion = false; StatusConexion = string.Empty;
        var mensajeUsuario = ChatMessage.CreateUser(texto);
        Mensajes.Add(mensajeUsuario);
        MensajeTexto = string.Empty;
        IsBusy = true;
        try
        {
            var request = new QaRequest { Pregunta = texto, EquipoId = EquipoSeleccionado.Id, ComponenteId = ComponenteSeleccionado?.Id,
                Historial = Mensajes.Where(m => m.Status == MessageStatus.Sent && (m.Role == MessageRole.User || m.Role == MessageRole.Assistant))
                    .TakeLast(4).Select(m => new MensajeHistorialDto { Rol = m.Role == MessageRole.User ? "user" : "assistant", Contenido = m.Texto }).ToList() };
            var respuesta = await _aiChatService.PreguntarAsync(request);
            var textoRespuesta = respuesta.Respuesta ?? "[No se recibió respuesta]";
            var esSinInfo = textoRespuesta.StartsWith("La documentación provista no contiene información", StringComparison.OrdinalIgnoreCase);
            if (!esSinInfo && respuesta.Fuentes is { Count: > 0 })
            {
                textoRespuesta += "\n\n---\n*Fuentes:*\n";
                foreach (var f in respuesta.Fuentes.DistinctBy(f => f.DocumentoTitulo))
                    textoRespuesta += $"- {f.DocumentoTitulo ?? "Sin título"} ({f.EquipoNombre ?? "N/A"})\n";
            }
            Mensajes.Add(ChatMessage.CreateAssistant(textoRespuesta));
        }
        catch (Exception ex) { Mensajes.Add(ChatMessage.CreateError($"Error: {ex.Message}")); }
        finally { IsBusy = false; }
    }

    [RelayCommand] private void LimpiarChat() => Mensajes.Clear();
    private static bool EstaConectado() => Connectivity.Current.NetworkAccess == NetworkAccess.Internet;
}
