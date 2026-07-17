using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class TaxonomyManagementPage : ContentPage
{
    private readonly TaxonomyManagementViewModel _viewModel;

    public TaxonomyManagementPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<TaxonomyManagementViewModel>()) { }

    public TaxonomyManagementPage(TaxonomyManagementViewModel viewModel)
    {
        try
        {
            System.Diagnostics.Debug.WriteLine("TaxonomyManagementPage: starting InitializeComponent");
            InitializeComponent();
            System.Diagnostics.Debug.WriteLine("TaxonomyManagementPage: InitializeComponent OK");
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"--- CRASH CRITICO MAUI TaxonomyManagementPage ---: {ex}");
            throw;
        }

        _viewModel = viewModel;
        BindingContext = viewModel;
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        await _viewModel.CargarTodoCommand.ExecuteAsync(null);
    }
}
