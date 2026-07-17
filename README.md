# DocuMaint — Guía de Desarrollo Local

Manual paso a paso para compilar, configurar y ejecutar todo el ecosistema en máquina local.

---

## 0. Prerrequisitos

| Componente | Versión recomendada | Verificar con |
|-----------|-------------------|---------------|
| .NET SDK | 8.0 | `dotnet --version` |
| SQL Server | 2022 Express o Developer | `sqlcmd -S localhost -Q "SELECT @@VERSION"` |
| Git | 2.40+ | `git --version` |
| Android Emulator | API 33+ | Android Studio → Device Manager |
| Cuenta OpenAI / DeepSeek | — | Para API Keys de embeddings y LLM |
| Cuenta Pinecone | Plan gratuito | Para índice vectorial |

---

## 1. Control de Versiones (Git + GitHub)

### 1.1 Inicializar repositorio local

```powershell
# Desde la raíz del proyecto
cd "C:\Users\humbe\OneDrive\Escritorio\Proyectos documentos"
git init
git branch -M main
```

### 1.2 Crear `.gitignore`

Crear en la raíz el archivo `.gitignore` con el contenido:

```gitignore
# ─── .NET Build Artifacts ─────────────────────────────
**/bin/
**/obj/
*.user
*.suo
*.cache
*.vs/
*.DotSettings
.vscode/

# ─── EF Core Migrations Snapshots (mantener migraciones, no snapshots locales) ───
# (las migraciones en sí van commitadas)

# ─── Secrets & Environment Files ───────────────────────
appsettings.Development.json
appsettings.*.local.json
*.pfx
*.crt
*.key
secrets.json

# ─── OS Files ──────────────────────────────────────────
Thumbs.db
.DS_Store
Desktop.ini

# ─── MAUI Specific ─────────────────────────────────────
*.apk
*.aab
*.ipa
*.app
```

### 1.3 Primer commit y push

```powershell
git add .
git commit -m "feat: arquitectura inicial DocuMaint — Clean Architecture, MAUI, RAG"
git remote add origin https://github.com/TU_USUARIO/DocuMaint.git
git push -u origin main
```

---

## 2. Configuración de Bases de Datos (Backend)

### 2.1 Cadena de conexión SQL Server

Crear `appsettings.Development.json` en `src/DocuMaint.WebAPI/`:

```json
{
  "ConnectionStrings": {
    "DefaultConnection": "Server=localhost;Database=DocuMaintDb;Trusted_Connection=True;TrustServerCertificate=True;MultipleActiveResultSets=true"
  },
  "Jwt": {
    "Key": "TU_CLAVE_SECRETA_DE_AL_MENOS_32_CARACTERES_AQUI",
    "Issuer": "DocuMaint",
    "Audience": "DocuMaintApp"
  },
  "Embedding": {
    "BaseUrl": "https://api.openai.com/v1",
    "ApiKey": "sk-tu-openai-api-key-aqui",
    "Model": "text-embedding-3-small"
  },
  "DeepSeek": {
    "ApiKey": "sk-tu-deepseek-api-key-aqui",
    "BaseUrl": "https://api.deepseek.com/v1",
    "ChatModel": "deepseek-chat"
  },
  "Pinecone": {
    "ApiKey": "pcsk_tu-pinecone-api-key-aqui",
    "IndexHost": "https://documaint-xxxxx.svc.aped-xxxx.pinecone.io",
    "DefaultNamespace": "documaint"
  },
  "Smtp": {
    "Host": "localhost",
    "Port": 1025,
    "UseSsl": false,
    "Username": "",
    "Password": "",
    "SenderEmail": "noreply@documaint.local",
    "SenderName": "DocuMaint"
  },
  "AWS": {
    "AccessKey": "",
    "SecretKey": ""
  },
  "Ses": {
    "Region": "us-east-1",
    "SenderEmail": ""
  }
}
```

> **IMPORTANTE:** Este archivo está en `.gitignore`. Nunca se commitea.

### 2.2 Migraciones EF Core

```powershell
# Instalar herramienta EF CLI si no la tienes
dotnet tool install --global dotnet-ef

# Navegar al proyecto WebAPI
cd src\DocuMaint.WebAPI

# Generar migración inicial
dotnet ef migrations add InitialCreate `
    --project ..\DocuMaint.Infrastructure `
    --startup-project . `
    --output-dir Data\Migrations

# Aplicar migraciones a la base de datos
dotnet ef database update
```

**Resultado esperado:** Tablas creadas en `DocuMaintDb`:

```
Empresas, Faenas, Usuarios, UsuariosFaenas, Categorias,
Equipos, Componentes, Documentos, DocumentosComponentes, DocumentoVersiones
```

### 2.3 Pinecone: crear índice vectorial

#### Opción A: Panel web de Pinecone

1. Ir a https://app.pinecone.io → API Keys → copiar la key
2. Ir a Indexes → Create Index
3. Configurar:
   | Campo | Valor |
   |-------|-------|
   | Name | `documaint` |
   | Dimensions | **1536** (text-embedding-3-small) |
   | Metric | cosine |
   | Pod Type | starter (gratuito para dev) |

4. Copiar el **Index Host** (formato: `https://documaint-xxxxx.svc.aped-xxxx.pinecone.io`)

#### Opción B: CLI de Pinecone (recomendado en CI/CD)

```powershell
# Instalar Pinecone CLI
pip install pinecone-cli

# Crear índice
pinecone create-index `
    --index-name documaint `
    --dimension 1536 `
    --metric cosine `
    --pod-type starter
```

#### Dimensiones según modelo de embeddings

| Modelo | Dimensión | Proveedor |
|--------|-----------|-----------|
| `text-embedding-3-small` | **1536** | OpenAI |
| `text-embedding-3-large` | 3072 | OpenAI |
| `text-embedding-ada-002` | 1536 | OpenAI |
| `bge-large-es` | 1024 | Self-hosted |

> La dimensión configurada en Pinecone **debe coincidir exactamente** con el modelo usado en `appsettings.json`.

---

## 3. Variables de Entorno y Secretos — Checklist

Antes de ejecutar la API, verifica que estos valores estén configurados:

| Key | Dónde | Obligatorio | Nota |
|-----|-------|:---:|------|
| `ConnectionStrings:DefaultConnection` | `appsettings.Development.json` | ✅ | SQL Server local |
| `Jwt:Key` | `appsettings.Development.json` | ✅ | Mínimo 32 caracteres |
| `Jwt:Issuer` | `appsettings.Development.json` | ✅ | `"DocuMaint"` |
| `Jwt:Audience` | `appsettings.Development.json` | ✅ | `"DocuMaintApp"` |
| `Embedding:ApiKey` | `appsettings.Development.json` | ✅ | OpenAI API Key |
| `Embedding:BaseUrl` | `appsettings.Development.json` | ✅ | `https://api.openai.com/v1` |
| `Embedding:Model` | `appsettings.Development.json` | ✅ | `text-embedding-3-small` |
| `Pinecone:ApiKey` | `appsettings.Development.json` | ✅ | Pinecone API Key |
| `Pinecone:IndexHost` | `appsettings.Development.json` | ✅ | Host copiado del panel |
| `Smtp:Host` | `appsettings.Development.json` | - | Para pruebas de email local |
| `DeepSeek:ApiKey` | `appsettings.Development.json` | - | Para chat RAG en producción |

> **Para desarrollo local sin email:** usa [Papercut SMTP](https://github.com/ChangemakerStudios/Papercut-SMTP) (Windows) o [Mailpit](https://github.com/axllent/mailpit) (Docker) para capturar correos sin enviarlos realmente.

```powershell
# Mailpit (Docker) — SMTP en localhost:1025, UI en localhost:8025
docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit
```

---

## 4. Ejecución del Backend (Web API)

### 4.1 Levantar la API + Worker

```powershell
cd src\DocuMaint.WebAPI

# Restaurar paquetes
dotnet restore

# Compilar y ejecutar
dotnet run
```

**Salida esperada:**

```
info: Microsoft.Hosting.Lifetime[14]
      Now listening on: https://localhost:7001
      Now listening on: http://localhost:5001
info: DocuMaint.Infrastructure.BackgroundServices.DocumentIngestionWorker[0]
      DocumentIngestionWorker iniciado
```

### 4.2 Verificar Swagger

Abrir navegador en: `https://localhost:7001/swagger`

Deberías ver todos los endpoints documentados:

```
/api/auth/login              POST
/api/auth/change-password    POST
/api/auth/invitar            POST
/api/auth/select-tenant      POST
/api/categorias              GET/POST/PUT/DELETE
/api/equipos                 GET/POST/PUT/DELETE
/api/componentes             GET/POST/PUT/DELETE
/api/documentos/upload       POST
/api/documentos/pendientes   GET
/api/documentos/sincronizar  GET
/api/qna/ask                 POST
```

### 4.3 Probar con un seed manual (SQL)

Ejecuta este script contra `DocuMaintDb` para tener datos de prueba:

```sql
-- 1. Empresa
INSERT INTO Empresas (Id, Nombre, Rut, Activo, FechaCreacion)
VALUES ('11111111-1111-1111-1111-111111111111', 'Minera Norte S.A.', '76.123.456-7', 1, GETUTCDATE());

-- 2. Faena
INSERT INTO Faenas (Id, EmpresaId, Nombre, Activo, FechaCreacion)
VALUES ('22222222-2222-2222-2222-222222222222', '11111111-1111-1111-1111-111111111111', 'Mina Principal', 1, GETUTCDATE());

-- 3. Usuario Admin (password: Admin123!)
--    Hash PBKDF2 pre-calculado para desarrollo
INSERT INTO Usuarios (Id, EmpresaId, Email, NombreCompleto, PasswordHash, Rol, DebeCambiarPassword, Activo, FechaCreacion)
VALUES ('33333333-3333-3333-3333-333333333333', '11111111-1111-1111-1111-111111111111',
        'admin@minera.cl', 'Admin Principal',
        'CHANGE_ME_WITH_REAL_HASH', 'AdminEmpresa', 0, 1, GETUTCDATE());
```

> Para generar el hash real, invoca `UserService.HashPassword("Admin123!")` desde un test unitario y copia el resultado.

---

## 5. Configuración de Red para .NET MAUI (Crítico)

### 5.1 El problema

Los emuladores Android/iOS ejecutan en una VM separada. `localhost` desde el emulador **NO apunta** a `localhost` de tu máquina host.

| Emulador | Dirección del host | Ejemplo URL |
|----------|-------------------|-------------|
| Android Emulator | `10.0.2.2` | `https://10.0.2.2:7001` |
| iOS Simulator | `localhost` | `https://localhost:7001` |
| Dispositivo físico USB | IP de tu PC en la red | `https://192.168.1.50:7001` |

### 5.2 Solución: `DeviceSpecificBaseUrl`

En `src/DocuMaint.Maui/MauiProgram.cs`, modificar la URL base dinámicamente:

```csharp
#if ANDROID
    var baseUrl = "https://10.0.2.2:7001";
#elif IOS
    var baseUrl = "https://localhost:7001";
#else
    var baseUrl = "https://localhost:7001";
#endif

builder.Services.AddHttpClient<OfflineSyncService>(client =>
{
    client.BaseAddress = new Uri(baseUrl);
    client.Timeout = TimeSpan.FromMinutes(10);
});

builder.Services.AddHttpClient<AiChatService>(client =>
{
    client.BaseAddress = new Uri(baseUrl);
    client.Timeout = TimeSpan.FromSeconds(60);
});

builder.Services.AddHttpClient<AdminApiService>(client =>
{
    client.BaseAddress = new Uri(baseUrl);
    client.Timeout = TimeSpan.FromMinutes(5);
});

builder.Services.AddHttpClient<ValidatorApiService>(client =>
{
    client.BaseAddress = new Uri(baseUrl);
    client.Timeout = TimeSpan.FromSeconds(30);
});
```

### 5.3 Certificado SSL en desarrollo

El emulador rechazará certificados autogenerados de `dotnet run`. Soluciones:

**Opción A: Deshabilitar validación SSL solo en DEBUG (recomendado)**

En `MauiProgram.cs`, después del `builder.Build()`:

```csharp
#if DEBUG
// Ignorar errores de certificado SSL en desarrollo
HttpClientHandler.ServerCertificateCustomValidationCallback =
    (message, cert, chain, errors) => true;
#endif
```

Para que esto funcione con `IHttpClientFactory`, configura el handler:

```csharp
builder.Services.AddHttpClient<OfflineSyncService>(client =>
{
    client.BaseAddress = new Uri(baseUrl);
    client.Timeout = TimeSpan.FromMinutes(10);
})
.ConfigurePrimaryHttpMessageHandler(() => new HttpClientHandler
{
    ServerCertificateCustomValidationCallback = (_, _, _, _) => true
});
```

**Opción B: Certificado de desarrollo de confianza (más seguro)**

```powershell
# Generar y confiar en el certificado dev de .NET
dotnet dev-certs https --trust
```

> Esto solo funciona para iOS Simulator y `localhost`. Para Android Emulator con `10.0.2.2`, usa la Opción A.

### 5.4 Permisos de red en Android

Verificar que `Platforms/Android/AndroidManifest.xml` contenga:

```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

Y en `Platforms/Android/MainApplication.cs`:

```csharp
// Permitir tráfico HTTP en debug (cleartext para 10.0.2.2)
#if DEBUG
[Application(UsesCleartextTraffic = true)]
#else
[Application]
#endif
```

---

## 6. Ejecución de la App Móvil (MAUI)

### 6.1 Compilar y lanzar en Android Emulator

```powershell
cd src\DocuMaint.Maui

# Listar emuladores disponibles
dotnet build -t:Run -f net8.0-android --no-restore

# O usar directamente:
dotnet build -f net8.0-android
```

Para lanzar en un emulador específico desde Visual Studio:
1. Seleccionar `Debug` + `Android Emulator` en la barra de herramientas
2. Elegir un dispositivo (ej: `Pixel 7 - API 34`)
3. Presionar F5

### 6.2 Verificar que SQLite + SQLCipher se inicializa

Buscar en los logs de la app (Output → Debug en VS):

```
info: DocuMaint.Maui.Services.DatabaseKeyService[0]
      Clave de encriptación generada y almacenada en SecureStorage

info: DocuMaint.Maui.Data.AppDbContextLocal[0]
      Base de datos local creada en: /data/data/.../files/documaint.db
```

Para verificar que la BD está encriptada, intentar abrirla con un visor SQLite estándar (ej. DB Browser for SQLite). Debe pedir contraseña.

### 6.3 Flujo de prueba de integración completo

1. **Backend corriendo:** `dotnet run` en `DocuMaint.WebAPI`
2. **Seed manual** ejecutado en SQL Server
3. **Pinecone** índice creado con dimensión 1536
4. **Emulador Android** iniciado

Probar el flujo completo:

```
Login (Admin) → Subir PDF → Validar → Aprobar →
Esperar que DocumentIngestionWorker indexe vectores →
Login (Tecnico) → Seleccionar Faena →
Sincronizar OfflineSyncService →
Abrir documento en Biblioteca Offline →
Probar Chat IA con pregunta sobre el manual
```

### 6.4 Resolución de problemas comunes

| Síntoma | Causa probable | Solución |
|---------|---------------|----------|
| `ERR_CONNECTION_REFUSED` en MAUI | URL base incorrecta | Android usa `10.0.2.2`, iOS usa `localhost` |
| `SSL handshake failed` | Certificado no confiable | Agregar `ServerCertificateCustomValidationCallback` |
| `401 Unauthorized` | JWT no enviado o expirado | Verificar `IAuthTokenProvider` tiene token |
| `SQLite Error 26: file is not a database` | BD no encriptada con SQLCipher | Verificar paquete `SQLitePCLRaw.bundle_e_sqlcipher` |
| Pinecone `dimension mismatch` | Dimensión de embedding ≠ dimensión del índice | Ambos deben ser 1536 |
| Migración EF Core falla | Proyecto incorrecto | Asegurar `--project` y `--startup-project` correctos |

---

## 7. Script de arranque rápido (PowerShell)

Guarda este script como `dev-start.ps1` en la raíz:

```powershell
param(
    [switch]$SkipDb
)

Write-Host "=== DocuMaint Dev Startup ===" -ForegroundColor Cyan

if (-not $SkipDb) {
    Write-Host "[1/4] Aplicando migraciones EF Core..." -ForegroundColor Yellow
    Push-Location src\DocuMaint.WebAPI
    dotnet ef database update
    Pop-Location
}

Write-Host "[2/4] Verificando Mailpit..." -ForegroundColor Yellow
docker start mailpit 2>$null
if ($LASTEXITCODE -ne 0) {
    docker run -d --name mailpit -p 1025:1025 -p 8025:8025 axllent/mailpit
}

Write-Host "[3/4] Levantando Web API..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "cd src\DocuMaint.WebAPI; dotnet run"

Write-Host "[4/4] Abriendo Swagger..." -ForegroundColor Yellow
Start-Sleep -Seconds 5
Start-Process "https://localhost:7001/swagger"

Write-Host "`n=== Todo listo ===" -ForegroundColor Green
Write-Host "API:      https://localhost:7001/swagger"
Write-Host "Mailpit:  http://localhost:8025"
Write-Host "MAUI:     Abrir en Visual Studio y ejecutar en emulador" -ForegroundColor Green
```

Ejecutar con:

```powershell
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass
.\dev-start.ps1
```

---

## 8. Estructura final del proyecto

```
DocuMaint/
├── .gitignore
├── dev-start.ps1
├── DocuMaint.sln
└── src/
    ├── DocuMaint.Domain/
    │   ├── Entities/      (Empresa, Faena, User, Category, Equipment, Component,
    │   │                    Document, DocumentVersion, DocumentComponent, UsuarioFaena)
    │   ├── Enums/          (UserRole, VersionStatus)
    │   └── Interfaces/    (ITenantProvider)
    ├── DocuMaint.Application/
    │   ├── Common/        (RetrievedChunk)
    │   ├── DTOs/           (Documents, Taxonomy)
    │   ├── Interfaces/     (IDocumentService, IVectorStoreService, IEmailService, ...)
    │   ├── Services/       (DocumentService, TaxonomyService, UserService, ...)
    │   └── Users/          (IUserService)
    ├── DocuMaint.Infrastructure/
    │   ├── Auth/           (TenantProvider, TokenService)
    │   ├── BackgroundServices/ (DocumentIngestionWorker)
    │   ├── Data/           (AppDbContext, Configurations/, Migrations/)
    │   └── Services/       (SmtpEmailService, PineconeVectorStoreService, ...)
    ├── DocuMaint.WebAPI/
    │   ├── Controllers/    (Auth, Categorias, Equipos, Documentos, Qna, ...)
    │   └── Program.cs
    └── DocuMaint.Maui/
        ├── Converters/     (ChatConverters)
        ├── Data/           (AppDbContextLocal)
        ├── DTOs/           (QaDtos, SyncDocumentDto, ...)
        ├── Interfaces/     (IAuthTokenProvider)
        ├── Models/         (DocumentoLocal, ChatMessage, ...)
        ├── Services/       (OfflineSyncService, AiChatService, SecureFileStorageService, ...)
        ├── ViewModels/     (ChatViewModel, DocumentLibraryViewModel, ...)
        └── Views/          (ChatPage, DocumentLibraryPage, ...)
```
