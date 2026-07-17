using DocuMaint.Maui.DTOs;
using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class DocumentUploadPage : ContentPage
{
    private readonly DocumentUploadViewModel _viewModel;

    public DocumentUploadPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<DocumentUploadViewModel>()) { }

    public DocumentUploadPage(DocumentUploadViewModel viewModel)
    {
        try
        {
            System.Diagnostics.Debug.WriteLine("DocumentUploadPage: starting InitializeComponent");
            InitializeComponent();
            System.Diagnostics.Debug.WriteLine("DocumentUploadPage: InitializeComponent OK");
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"--- CRASH CRITICO MAUI DocumentUploadPage ---: {ex}");
            throw;
        }

        _viewModel = viewModel;
        BindingContext = viewModel;
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        await _viewModel.CargarCatalogosCommand.ExecuteAsync(null);
    }

    private void OnComponenteSelected(object? sender, EventArgs e)
    {
        if (sender is Picker picker && picker.SelectedItem is TaxonomyItemDto item)
        {
            _viewModel.AgregarComponenteCommand.Execute(item);
            picker.SelectedIndex = -1;
        }
    }
}
