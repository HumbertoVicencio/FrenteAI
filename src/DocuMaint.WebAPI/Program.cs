using System.Security.Claims;
using System.Text;
using Amazon;
using Amazon.Runtime;
using Amazon.SimpleEmail;
using DocuMaint.Application.Interfaces;
using DocuMaint.Application.Services;

using DocuMaint.Application.Validators;
using DocuMaint.Domain.Interfaces;
using DocuMaint.Infrastructure.Auth;
using DocuMaint.Infrastructure.BackgroundServices;
using DocuMaint.Infrastructure.Data;
using DocuMaint.Infrastructure.Services;
using DocuMaint.WebAPI.Middleware;
using FluentValidation;
using FluentValidation.AspNetCore;
using Microsoft.AspNetCore.Authentication.JwtBearer;
using Microsoft.EntityFrameworkCore;
using Microsoft.Extensions.Options;
using Microsoft.IdentityModel.Tokens;
using Microsoft.OpenApi.Models;
using OpenAI;

var builder = WebApplication.CreateBuilder(args);

// ─── EF Core (SQL Server) ─────────────────────────────────────────
builder.Services.AddDbContext<AppDbContext>(options =>
    options.UseSqlServer(builder.Configuration.GetConnectionString("DefaultConnection")));

// ─── Tenant Resolution ────────────────────────────────────────────
builder.Services.AddHttpContextAccessor();
builder.Services.AddScoped<ITenantProvider, TenantProvider>();

// ─── Email Service (Strategy by environment) ──────────────────────
if (builder.Environment.IsProduction())
{
    var sesSection = builder.Configuration.GetSection(SesOptions.SectionName);
    builder.Services.Configure<SesOptions>(sesSection);

    var sesOpts = sesSection.Get<SesOptions>()!;
    var credentials = new BasicAWSCredentials(
        builder.Configuration["AWS:AccessKey"],
        builder.Configuration["AWS:SecretKey"]);

    builder.Services.AddSingleton<IAmazonSimpleEmailService>(
        new AmazonSimpleEmailServiceClient(credentials, RegionEndpoint.GetBySystemName(sesOpts.Region)));

    builder.Services.AddScoped<IEmailService, AmazonSesEmailService>();
}
else
{
    builder.Services.Configure<SmtpOptions>(
        builder.Configuration.GetSection(SmtpOptions.SectionName));

    builder.Services.AddScoped<IEmailService, SmtpEmailService>();
}

// ─── JWT Authentication ───────────────────────────────────────────
var jwtKey = builder.Configuration["Jwt:Key"]
    ?? throw new InvalidOperationException("Jwt:Key no configurada.");

builder.Services.AddSingleton<ITokenService>(new TokenService(
    jwtKey,
    builder.Configuration["Jwt:Issuer"] ?? "DocuMaint",
    builder.Configuration["Jwt:Audience"] ?? "DocuMaintApp"));

builder.Services.AddAuthentication(JwtBearerDefaults.AuthenticationScheme)
    .AddJwtBearer(options =>
    {
        options.MapInboundClaims = false;
        options.TokenValidationParameters = new TokenValidationParameters
        {
            ValidateIssuer = true,
            ValidateAudience = true,
            ValidateLifetime = true,
            ValidateIssuerSigningKey = true,
            ValidIssuer = builder.Configuration["Jwt:Issuer"],
            ValidAudience = builder.Configuration["Jwt:Audience"],
            IssuerSigningKey = new SymmetricSecurityKey(Encoding.UTF8.GetBytes(jwtKey)),
            RoleClaimType = "role",
            NameClaimType = ClaimTypes.NameIdentifier
        };
    });

builder.Services.AddAuthorization();

// ─── OpenAI Client (Embeddings) ───────────────────────────────────
builder.Services.AddSingleton(sp =>
{
    var cfg = builder.Configuration;
    var options = new OpenAIClientOptions
    {
        Endpoint = new Uri(cfg["Embedding:BaseUrl"] ?? "https://api.openai.com/v1")
    };
    return new OpenAIClient(
        new System.ClientModel.ApiKeyCredential(cfg["Embedding:ApiKey"]!), options);
});

builder.Services.Configure<EmbeddingOptions>(
    builder.Configuration.GetSection(EmbeddingOptions.SectionName));

// ─── Pinecone Vector DB ───────────────────────────────────────────
builder.Services.Configure<PineconeOptions>(
    builder.Configuration.GetSection(PineconeOptions.SectionName));

builder.Services.AddHttpClient("Pinecone", (sp, client) =>
{
    var opts = sp.GetRequiredService<IOptions<PineconeOptions>>().Value;
    client.BaseAddress = new Uri(opts.IndexHost.TrimEnd('/'));
    client.DefaultRequestHeaders.Add("Api-Key", opts.ApiKey);
    client.DefaultRequestHeaders.Accept.Add(
        new System.Net.Http.Headers.MediaTypeWithQualityHeaderValue("application/json"));
});

// ─── AutoMapper ───────────────────────────────────────────────────
builder.Services.AddAutoMapper(typeof(DocuMaint.Application.Mapping.DocuMaintProfile));

// ─── Ingestion Channel (Singleton, productor-consumidor) ──────────
builder.Services.Configure<DocuMaint.Application.Options.IngestionChannelOptions>(
    builder.Configuration.GetSection(DocuMaint.Application.Options.IngestionChannelOptions.SectionName));
builder.Services.AddSingleton<IDocumentIngestionChannel, DocumentIngestionChannel>();

// ─── Application Services ─────────────────────────────────────────
builder.Services.AddScoped<IUserService, UserService>();
builder.Services.AddScoped<ITaxonomyService, TaxonomyService>();
builder.Services.AddScoped<IDocumentService, DocumentService>();
builder.Services.AddScoped<IAdminService, AdminService>();
builder.Services.AddScoped<IQnaAnalyticsService, QnaAnalyticsService>();

// ─── Infrastructure Services ──────────────────────────────────────
builder.Services.Configure<StorageOptions>(
    builder.Configuration.GetSection(StorageOptions.SectionName));
builder.Services.AddScoped<IPdfProcessingService, PdfProcessingService>();
builder.Services.AddScoped<IPdfStorageService, LocalPdfStorageService>();
builder.Services.AddScoped<IEmbeddingService, OpenAIEmbeddingService>();
builder.Services.AddScoped<IVectorStoreService, PineconeVectorStoreService>();
builder.Services.AddScoped<ILLMService, OpenAILLMService>();

// ─── Background Worker ────────────────────────────────────────────
builder.Services.AddHostedService<DocumentIngestionWorker>();

// ─── Controllers + Swagger ────────────────────────────────────────
builder.Services.AddValidatorsFromAssembly(typeof(DocuMaint.Application.DTOs.Usuario.InvitarUsuarioRequestDto).Assembly);
builder.Services.AddFluentValidationAutoValidation();
builder.Services.AddControllers();
builder.Services.AddEndpointsApiExplorer();
builder.Services.AddSwaggerGen(c =>
{
    c.SwaggerDoc("v1", new OpenApiInfo { Title = "FrenteAI API", Version = "v1" });

    c.AddSecurityDefinition("Bearer", new OpenApiSecurityScheme
    {
        Description = "JWT Authorization header. Ejemplo: Bearer {token}",
        Name = "Authorization",
        In = ParameterLocation.Header,
        Type = SecuritySchemeType.Http,
        Scheme = "bearer",
        BearerFormat = "JWT"
    });

    c.AddSecurityRequirement(new OpenApiSecurityRequirement
    {
        {
            new OpenApiSecurityScheme
            {
                Reference = new OpenApiReference
                {
                    Type = ReferenceType.SecurityScheme,
                    Id = "Bearer"
                }
            },
            Array.Empty<string>()
        }
    });
});

var app = builder.Build();

var loggerFactory = app.Services.GetRequiredService<ILoggerFactory>();
var logger = loggerFactory.CreateLogger("Startup");
// Apagado por defecto: en un ambiente real, sembrar sin querer sobre una BD vacía crearía una
// empresa/cuenta falsa con password conocida (ver DbSeeder). Se habilita explícitamente con
// Seed:Enabled=true (junto a los valores reales Seed:CompanyName/AdminEmail/etc.) para el
// bootstrap único del primer tenant real; es seguro dejarlo encendido después, ya que el propio
// seeder se salta si la tabla Empresas ya tiene filas.
if (builder.Configuration.GetValue<bool>("Seed:Enabled"))
{
    try
    {
        await DbSeeder.SeedAsync(app.Services);
    }
    catch (Exception ex)
    {
        logger.LogError(ex, "DbSeeder falló. La API continúa sin datos de prueba.");
    }
}

if (app.Environment.IsDevelopment())
{
    app.UseDeveloperExceptionPage();
    app.UseSwagger();
    app.UseSwaggerUI();
}

app.UseMiddleware<GlobalExceptionMiddleware>();
app.UseAuthentication();
app.UseAuthorization();
app.UseMiddleware<TenantMiddleware>();
app.MapControllers();

app.Run();
