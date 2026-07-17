using DocuMaint.Maui.ViewModels;

namespace DocuMaint.Maui.Views;

public partial class ChangePasswordPage : ContentPage
{
    public ChangePasswordPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<ChangePasswordViewModel>()) { }

    public ChangePasswordPage(ChangePasswordViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }
}
