using DocuMaint.Maui.ViewModels.Admin;

namespace DocuMaint.Maui.Views.Admin;

public partial class AdminDocumentosPage : ContentPage
{
    public AdminDocumentosPage(AdminDocumentosViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }

    protected override void OnAppearing()
    {
        base.OnAppearing();
        _ = ((AdminDocumentosViewModel)BindingContext).CargarCommand.ExecuteAsync(null);
    }
}
