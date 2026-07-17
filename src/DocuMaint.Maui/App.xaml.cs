namespace DocuMaint.Maui;

public partial class App : Microsoft.Maui.Controls.Application
{
    public App()
    {
        try
        {
            InitializeComponent();
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"App CRASH: {ex}");
            throw;
        }
    }

    protected override Window CreateWindow(IActivationState? activationState)
    {
        try
        {
            return new Window(IPlatformApplication.Current!.Services.GetRequiredService<AppShell>());
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"App CreateWindow CRASH: {ex}");
            throw;
        }
    }
}
