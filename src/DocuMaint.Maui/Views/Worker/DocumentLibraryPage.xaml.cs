using DocuMaint.Maui.ViewModels.Worker;

namespace DocuMaint.Maui.Views.Worker;

public partial class DocumentLibraryPage : ContentPage
{
    private readonly DocumentLibraryViewModel _viewModel;

    public DocumentLibraryPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<DocumentLibraryViewModel>()) { }

    public DocumentLibraryPage(DocumentLibraryViewModel viewModel)
    {
        try
        {
            InitializeComponent();
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"DocumentLibraryPage CRASH: {ex}");
            throw;
        }
        _viewModel = viewModel;
        BindingContext = viewModel;
        _viewModel.PropertyChanged += OnViewModelPropertyChanged;
        DocsCollection.ItemTemplate = (DataTemplate)Resources["GridTemplate"];
    }

    private void OnViewModelPropertyChanged(object? sender, System.ComponentModel.PropertyChangedEventArgs e)
    {
        if (e.PropertyName == nameof(DocumentLibraryViewModel.EsVistaMosaico))
        {
            MainThread.BeginInvokeOnMainThread(() =>
            {
                if (_viewModel.EsVistaMosaico)
                {
                    DocsCollection.ItemsLayout = new GridItemsLayout(3, ItemsLayoutOrientation.Vertical);
                    DocsCollection.ItemTemplate = (DataTemplate)Resources["GridTemplate"];
                }
                else
                {
                    DocsCollection.ItemsLayout = new LinearItemsLayout(ItemsLayoutOrientation.Vertical);
                    DocsCollection.ItemTemplate = (DataTemplate)Resources["ListTemplate"];
                }
            });
        }
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        await _viewModel.SincronizarAutomaticamenteCommand.ExecuteAsync(null);
    }
}
