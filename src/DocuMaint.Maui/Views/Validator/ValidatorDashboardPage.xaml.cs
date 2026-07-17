using DocuMaint.Maui.ViewModels.Validator;

namespace DocuMaint.Maui.Views.Validator;

public partial class ValidatorDashboardPage : ContentPage
{
    private readonly ValidatorDashboardViewModel _viewModel;

    public ValidatorDashboardPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<ValidatorDashboardViewModel>()) { }

    public ValidatorDashboardPage(ValidatorDashboardViewModel viewModel)
    {
        try
        {
            System.Diagnostics.Debug.WriteLine("ValidatorDashboardPage: starting InitializeComponent");
            InitializeComponent();
            System.Diagnostics.Debug.WriteLine("ValidatorDashboardPage: InitializeComponent OK");
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"--- CRASH CRITICO MAUI ValidatorDashboardPage ---: {ex}");
            throw;
        }

        _viewModel = viewModel;
        BindingContext = viewModel;
    }

    protected override async void OnAppearing()
    {
        base.OnAppearing();
        await _viewModel.CargarPendientesCommand.ExecuteAsync(null);
    }
}
