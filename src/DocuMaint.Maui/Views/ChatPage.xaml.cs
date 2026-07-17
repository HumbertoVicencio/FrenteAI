using System.Collections.Specialized;
using DocuMaint.Maui.ViewModels;

namespace DocuMaint.Maui.Views;

public partial class ChatPage : ContentPage
{
    private readonly ChatViewModel _viewModel;

    public ChatPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<ChatViewModel>()) { }

    public ChatPage(ChatViewModel viewModel)
    {
        try
        {
            InitializeComponent();
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"CHAT CRASH: {ex}");
            throw;
        }

        _viewModel = viewModel;
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        if (_viewModel.Equipos.Count == 0)
            _ = _viewModel.CargarDatosCommand.ExecuteAsync(null);
    }

    protected override void OnBindingContextChanged()
    {
        base.OnBindingContextChanged();
        if (BindingContext is ChatViewModel vm)
        {
            vm.Mensajes.CollectionChanged += OnMensajesChanged;
        }
    }

    private void OnMensajesChanged(object? sender, NotifyCollectionChangedEventArgs e)
    {
        if (e.Action == NotifyCollectionChangedAction.Add && _viewModel.Mensajes.Count > 0)
        {
            MainThread.BeginInvokeOnMainThread(() =>
            {
                try
                {
                    MessagesCollection.ScrollTo(
                        _viewModel.Mensajes.Count - 1,
                        position: ScrollToPosition.End,
                        animate: true);
                }
                catch
                {
                    // Ignorar error de scroll en inicialización
                }
            });
        }
    }
}
