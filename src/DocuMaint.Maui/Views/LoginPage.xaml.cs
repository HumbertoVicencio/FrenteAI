using DocuMaint.Maui.ViewModels;

namespace DocuMaint.Maui.Views;

public partial class LoginPage : ContentPage
{
    public LoginPage() : this(IPlatformApplication.Current!.Services.GetRequiredService<LoginViewModel>()) { }

    public LoginPage(LoginViewModel viewModel)
    {
        InitializeComponent();
        BindingContext = viewModel;
    }
}
