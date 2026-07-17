using System.IdentityModel.Tokens.Jwt;
using DocuMaint.Maui.Views;
using DocuMaint.Maui.Views.Admin;
using DocuMaint.Maui.Views.Validator;
using DocuMaint.Maui.Views.Worker;

namespace DocuMaint.Maui;

public partial class AppShell : Shell
{
    public AppShell()
    {
        try { InitializeComponent(); }
        catch (Exception ex) { System.Diagnostics.Debug.WriteLine($"SHELL CRASH: {ex}"); throw; }

        Routing.RegisterRoute("ChangePassword", typeof(ChangePasswordPage));
        Routing.RegisterRoute("VisorPdf", typeof(VisorPdfPage));
        Routing.RegisterRoute("chat", typeof(ChatPage));
        Routing.RegisterRoute("validacion", typeof(ValidatorDashboardPage));
        Routing.RegisterRoute("taxonomia", typeof(TaxonomyManagementPage));
        Routing.RegisterRoute("upload", typeof(DocumentUploadPage));
        Routing.RegisterRoute("admindocs", typeof(AdminDocumentosPage));
    }

    public async Task ConfigurarRolesAsync()
    {
        var token = await SecureStorage.Default.GetAsync("DocuMaint.JwtToken");
        if (string.IsNullOrEmpty(token)) return;

        var roles = ExtraerRolesDelToken(token);
        var email = ExtraerEmailDelToken(token);

        FlyoutEmail.Text = email ?? "Sin sesión";
        FlyoutRol.Text = string.Join(" · ", roles.Distinct());

        var esAdmin = roles.Any(r => r.Equals("AdminDocumentos", StringComparison.OrdinalIgnoreCase)
                                  || r.Equals("SysAdmin", StringComparison.OrdinalIgnoreCase)
                                  || r.Equals("AdminEmpresa", StringComparison.OrdinalIgnoreCase));
        var esValidador = roles.Any(r => r.Equals("ValidadorDocumentos", StringComparison.OrdinalIgnoreCase));

        FlyoutValidacion.IsVisible = esValidador || esAdmin;
        FlyoutParametros.IsVisible = esAdmin;
        FlyoutUpload.IsVisible = esAdmin;
    }

    public async Task CambiarContextoFaenaAsync(Guid nuevaFaenaId, string nuevoToken)
    {
        await SecureStorage.Default.SetAsync("DocuMaint.JwtToken", nuevoToken);
        await ConfigurarRolesAsync();
        await GoToAsync("//inicio/home");
    }

    private static List<string> ExtraerRolesDelToken(string token)
    {
        try
        {
            var jwt = new JwtSecurityTokenHandler().ReadJwtToken(token);
            return jwt.Claims.Where(c => c.Type == "role").Select(c => c.Value).ToList();
        }
        catch { return new List<string>(); }
    }

    private static string? ExtraerEmailDelToken(string token)
    {
        try
        {
            var jwt = new JwtSecurityTokenHandler().ReadJwtToken(token);
            return jwt.Claims.FirstOrDefault(c => c.Type == "email" || c.Type == "http://schemas.xmlsoap.org/ws/2005/05/identity/claims/emailaddress")?.Value;
        }
        catch { return null; }
    }
}
