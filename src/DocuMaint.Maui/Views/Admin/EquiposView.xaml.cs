using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class EquiposView : ContentPage
{
    public EquiposView(EquiposViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        if (BindingContext is EquiposViewModel vm && vm.Equipos.Count == 0)
            _ = vm.CargarEquiposCommand.ExecuteAsync(null);
    }
}
