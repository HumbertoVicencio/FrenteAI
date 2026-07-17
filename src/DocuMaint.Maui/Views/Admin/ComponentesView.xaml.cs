using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class ComponentesView : ContentPage
{
    public ComponentesView(ComponentesViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        if (BindingContext is ComponentesViewModel vm && vm.Componentes.Count == 0)
            _ = vm.CargarComponentesCommand.ExecuteAsync(null);
    }
}
