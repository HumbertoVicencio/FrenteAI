using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class ParametrosView : ContentPage
{
    private readonly ParametrosViewModel _viewModel;

    public ParametrosView(ParametrosViewModel viewModel)
    {
        InitializeComponent();
        _viewModel = viewModel;
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        _ = _viewModel.CargarCommand.ExecuteAsync(null);
    }
}
