using CommunityToolkit.Maui;
using DocuMaint.Maui.Data;
using DocuMaint.Maui.Interfaces;
using DocuMaint.Maui.Services;
using DocuMaint.Maui.ViewModels;
using DocuMaint.Maui.ViewModels.Admin;
using DocuMaint.Maui.ViewModels.Validator;
using DocuMaint.Maui.ViewModels.Worker;
using DocuMaint.Maui.Views;
using DocuMaint.Maui.Views.Admin;
using DocuMaint.Maui.Views.Validator;
using DocuMaint.Maui.Views.Worker;
using Microsoft.Extensions.Logging;
using Microsoft.Maui.Handlers;

namespace DocuMaint.Maui;

public static class MauiProgram
{
    public static MauiApp CreateMauiApp()
    {
        try
        {
            System.Diagnostics.Debug.WriteLine("MauiProgram: Iniciando CreateMauiApp");

            // Remover bordes nativos de Entry y Picker
            EntryHandler.Mapper.AppendToMapping("LuminaEntry", (handler, _) =>
            {
#if ANDROID
                handler.PlatformView.BackgroundTintList =
                    Android.Content.Res.ColorStateList.ValueOf(Android.Graphics.Color.Transparent);
#elif IOS
                handler.PlatformView.BorderStyle = UIKit.UITextBorderStyle.None;
                handler.PlatformView.BackgroundColor = UIKit.UIColor.Clear;
#endif
            });

            PickerHandler.Mapper.AppendToMapping("LuminaPicker", (handler, _) =>
            {
#if ANDROID
                handler.PlatformView.BackgroundTintList =
                    Android.Content.Res.ColorStateList.ValueOf(Android.Graphics.Color.Transparent);
#endif
            });

            var builder = MauiApp.CreateBuilder();
            builder
                .UseMauiApp<App>()
                .UseMauiCommunityToolkit()
                .ConfigureFonts(fonts =>
                {
                    fonts.AddFont("OpenSans-Regular.ttf", "OpenSansRegular");
                    fonts.AddFont("OpenSans-Semibold.ttf", "OpenSansSemibold");
                });

            var baseUrl = Preferences.Default.Get("ApiBaseUrl", "");
            if (string.IsNullOrEmpty(baseUrl))
            {
#if ANDROID
                baseUrl = "http://10.0.2.2:5023";
#elif IOS
                baseUrl = "https://localhost:7216";
#else
                baseUrl = "https://localhost:7216";
#endif
            }

            builder.Services.AddSingleton<DatabaseKeyService>();
            builder.Services.AddSingleton<IPdfPageRenderService, PdfRenderService>();
            builder.Services.AddSingleton<SecureFileStorageService>();
            builder.Services.AddSingleton<TempFileManager>();
            builder.Services.AddSingleton<IAuthTokenProvider, AuthTokenProvider>();

            builder.Services.AddTransient<TenantHttpHandler>();

            builder.Services.AddHttpClient<OfflineSyncService>(client =>
            {
                client.BaseAddress = new Uri(baseUrl);
                client.Timeout = TimeSpan.FromMinutes(10);
            }).ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
            {
                ServerCertificateCustomValidationCallback = (_, _, _, _) => true
            }).AddHttpMessageHandler<TenantHttpHandler>();

            builder.Services.AddHttpClient<AiChatService>(client =>
            {
                client.BaseAddress = new Uri(baseUrl);
                client.Timeout = TimeSpan.FromSeconds(60);
            }).ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
            {
                ServerCertificateCustomValidationCallback = (_, _, _, _) => true
            }).AddHttpMessageHandler<TenantHttpHandler>();

            builder.Services.AddHttpClient<AdminApiService>(client =>
            {
                client.BaseAddress = new Uri(baseUrl);
                client.Timeout = TimeSpan.FromMinutes(5);
            }).ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
            {
                ServerCertificateCustomValidationCallback = (_, _, _, _) => true
            }).AddHttpMessageHandler<TenantHttpHandler>();

            builder.Services.AddHttpClient<ValidatorApiService>(client =>
            {
                client.BaseAddress = new Uri(baseUrl);
                client.Timeout = TimeSpan.FromSeconds(30);
            }).ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
            {
                ServerCertificateCustomValidationCallback = (_, _, _, _) => true
            }).AddHttpMessageHandler<TenantHttpHandler>();

            builder.Services.AddHttpClient<AuthService>(client =>
            {
                client.BaseAddress = new Uri(baseUrl);
                client.Timeout = TimeSpan.FromSeconds(30);
            }).ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
            {
                ServerCertificateCustomValidationCallback = (_, _, _, _) => true
            });

            builder.Services.AddDbContext<AppDbContextLocal>();

            builder.Services.AddTransient<LoginViewModel>();
            builder.Services.AddTransient<LoginPage>();

            builder.Services.AddTransient<HomeViewModel>();
            builder.Services.AddTransient<HomeView>();

            builder.Services.AddTransient<ChangePasswordViewModel>();
            builder.Services.AddTransient<ChangePasswordPage>();

            builder.Services.AddTransient<ChatViewModel>();
            builder.Services.AddTransient<ChatPage>();

            builder.Services.AddTransient<DocumentLibraryViewModel>();
            builder.Services.AddTransient<DocumentLibraryPage>();

            builder.Services.AddTransient<VisorPdfViewModel>();
            builder.Services.AddTransient<VisorPdfPage>();

            builder.Services.AddTransient<ValidatorDashboardViewModel>();
            builder.Services.AddTransient<ValidatorDashboardPage>();

            builder.Services.AddTransient<TaxonomyManagementViewModel>();
            builder.Services.AddTransient<TaxonomyManagementPage>();

            builder.Services.AddTransient<DocumentUploadViewModel>();
            builder.Services.AddTransient<DocumentUploadPage>();

            builder.Services.AddTransient<AdminDocumentosViewModel>();
            builder.Services.AddTransient<AdminDocumentosPage>();

            builder.Services.AddTransient<EquiposView>();
            builder.Services.AddTransient<EquiposViewModel>();
            builder.Services.AddTransient<ComponentesView>();
            builder.Services.AddTransient<ComponentesViewModel>();
            builder.Services.AddTransient<CategoriasView>();
            builder.Services.AddTransient<CategoriasViewModel>();

            builder.Services.AddTransient<ParametrosView>();
            builder.Services.AddTransient<ParametrosViewModel>();

            builder.Services.AddTransient<AppShell>();

#if DEBUG
            builder.Logging.AddDebug();
#endif

            var app = builder.Build();
            System.Diagnostics.Debug.WriteLine("MauiProgram: builder.Build() OK");

            var keyService = app.Services.GetRequiredService<DatabaseKeyService>();
            Task.Run(() => keyService.InitializeAsync()).GetAwaiter().GetResult();
            System.Diagnostics.Debug.WriteLine("MauiProgram: DatabaseKeyService inicializado");

            using (var scope = app.Services.CreateScope())
            {
                var db = scope.ServiceProvider.GetRequiredService<AppDbContextLocal>();
                db.Database.EnsureCreated();
                System.Diagnostics.Debug.WriteLine("MauiProgram: SQLite schema creado (EnsureCreated)");
            }

            return app;
        }
        catch (Exception ex)
        {
            System.Diagnostics.Debug.WriteLine($"--- CRASH CRITICO MAUI MauiProgram ---: {ex}");
            System.Diagnostics.Debug.WriteLine($"--- INNER ---: {ex.InnerException}");
            throw;
        }
    }
}
