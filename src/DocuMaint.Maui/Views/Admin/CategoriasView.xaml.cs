using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class CategoriasView : ContentPage
{
    public CategoriasView(CategoriasViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        if (BindingContext is CategoriasViewModel vm && vm.Categorias.Count == 0)
            _ = vm.CargarCategoriasCommand.ExecuteAsync(null);
    }
}
