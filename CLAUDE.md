# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

DocuMaint (product name "FrenteAI" / "FrenteIA") is a multi-tenant SaaS for managing technical maintenance manuals for mining equipment, with an AI-powered Q&A assistant (RAG) that lets field technicians ask questions against approved PDF manuals. It has two components:

- **Backend**: ASP.NET Core Web API (`DocuMaint.WebAPI`) in Clean Architecture, backed by SQL Server, Pinecone (vector store), and OpenAI/DeepSeek (embeddings + LLM).
- **Mobile client**: `src/DocuMaint.Android`, a native Kotlin/Jetpack Compose Android app, used by technicians in the field (offline-first, with a local Room database for cached manuals/chat history). It is a Gradle project, not part of the `SistemaMineroSaaS.sln` solution, but it is the real, actively-developed client and talks to the real backend APIs — don't assume otherwise.

A Flutter prototype (`documaint_flutter/`) and a later .NET MAUI client (`DocuMaint.Maui`) were both earlier mobile clients and have been retired in favor of the native Android app — don't resurrect either.

## Commands

All backend commands are run from the repo root using the solution file, or from `src/DocuMaint.WebAPI` for API-specific/EF commands.

```powershell
# Restore & build the whole solution
dotnet restore SistemaMineroSaaS.sln
dotnet build SistemaMineroSaaS.sln

# Run the API (+ background ingestion worker) — from src/DocuMaint.WebAPI
dotnet run --project src\DocuMaint.WebAPI

# Run all tests
dotnet test src\DocuMaint.Tests\DocuMaint.Tests.csproj

# Run a single test (xUnit fully-qualified name filter)
dotnet test src\DocuMaint.Tests\DocuMaint.Tests.csproj --filter "FullyQualifiedName~PasswordHasherTests"
dotnet test src\DocuMaint.Tests\DocuMaint.Tests.csproj --filter "FullyQualifiedName~PasswordHasherTests.Verify_ShouldReturnTrue_ForCorrectPassword"

# EF Core migrations (from src/DocuMaint.WebAPI — Infrastructure holds the DbContext, WebAPI is the startup project)
dotnet ef migrations add <Name> --project ..\DocuMaint.Infrastructure --startup-project . --output-dir Data\Migrations
dotnet ef database update --project ..\DocuMaint.Infrastructure --startup-project .
```

Android app (build/run from Android Studio is the practical path; also buildable from the CLI):

```powershell
cd src\DocuMaint.Android
./gradlew :app:compileDebugKotlin
./gradlew :app:installDebug   # requires a running emulator/device (adb devices)
```

The solution requires the .NET 8 SDK for the WebAPI/Application/Domain/Infrastructure/Tests projects (`net8.0`).

Local dev setup (SQL Server connection string, JWT key, OpenAI/Pinecone keys, SMTP) goes in `src/DocuMaint.WebAPI/appsettings.Development.json`, which is gitignored — see `README.md` for the full walkthrough (DB seed script, Pinecone index creation, Android emulator networking, etc.). `README.md` is in Spanish and is the canonical local-setup guide; consult it before re-deriving setup steps.

## Architecture

### Clean Architecture layering

```
DocuMaint.Domain          — entities, enums, no dependencies
DocuMaint.Application     — DTOs, interfaces, validators, AutoMapper profiles, orchestration primitives (depends on Domain)
DocuMaint.Infrastructure  — EF Core, external services (OpenAI, Pinecone, SMTP/SES, PDF parsing), background worker (depends on Application + Domain)
DocuMaint.WebAPI          — controllers, DI wiring, middleware (depends on all three)
DocuMaint.Tests           — xUnit tests for Application + Infrastructure
src/DocuMaint.Android     — mobile client, separate Gradle/Kotlin project (not part of the .NET solution), talks to DocuMaint.WebAPI over HTTP
```

Domain entities (`Empresa`, `Faena`, `User`, `Category`, `Equipment`, `Component`, `Document`, `DocumentVersion`, `DocumentComponent`, `UsuarioFaena`) are DDD-ish: private setters, factory constructors, behavior methods (e.g. `Document.ObtenerVersionActiva()`, `EntityBase.MarcarInactivo()`). Most inherit `EntityBase` (soft-delete via `Activo`, audit fields auto-populated in `AppDbContext.SaveChangesAsync`).

### Multi-tenancy model

Two-level tenancy: **Empresa** (company) → **Faena** (site/mine). A user has one company-level `Role` plus per-site roles via `UsuarioFaena`.

- `ITenantProvider` (Domain interface, `Infrastructure/Auth/TenantProvider.cs`) resolves `EmpresaActualId`/`FaenaActualId`/`UsuarioId` from JWT claims (`EmpresaId`, `FaenaId`, `NameIdentifier`).
- `TenantMiddleware` (WebAPI) lets a request override `FaenaActualId` via an `X-Faena-Id` header, on top of the JWT claim — used when a technician has access to multiple sites.
- `AppDbContext.OnModelCreating` applies global EF query filters scoped to `EmpresaActualId` (and `FaenaActualId` where applicable) on `Category`, `Equipment`, `Component`, `Document`. Queries that must cross tenants (e.g. worker/sync jobs) explicitly call `.IgnoreQueryFilters()`.
- Login (`AuthController.Login`) issues a JWT with `EmpresaId` and, if the user belongs to exactly one site, an automatic `FaenaId`; otherwise the client must call `POST /api/auth/select-tenant` to get a re-issued token scoped to a chosen site.
- Roles: `SysAdmin`, `AdminEmpresa`, `AdminDocumentos`, `ValidadorDocumentos`, `Tecnico`, `VisualizadorDocumento` (`Domain/Enums/UserRole.cs`).

Middleware order in `Program.cs` matters: `UseAuthentication` → `UseAuthorization` → `TenantMiddleware` (so JWT claims are already populated when tenant resolution runs), then `MapControllers`.

### Document lifecycle & RAG ingestion pipeline

Document versions move through `VersionStatus`: `Pending → Approved/Rejected`, and a later approved version supersedes the previous one, which becomes `Archived` (see `Domain/Enums/VersionStatus.cs`, `DocumentVersion` entity methods `Aprobar`/`Rechazar`/`Archivar`/`Reactivar`).

1. `DocumentService.UploadAsync` — uploads a new document (v1) or a new version of an existing one; stores the PDF via `IPdfStorageService` and persists metadata inside a DB transaction.
2. `DocumentService.AprobarAsync` — a validator approves a pending version: archives any prior approved version's vectors in Pinecone, marks the new version `Approved`, and writes the document ID onto `IDocumentIngestionChannel` (an in-process bounded `System.Threading.Channels` producer/consumer, singleton).
3. `DocumentIngestionWorker` (`BackgroundService`, hosted service) consumes the channel and, per document: extracts PDF text (`IPdfProcessingService`/PdfPig) → chunks it → generates embeddings (`IEmbeddingService`/OpenAI) → upserts vectors+metadata into Pinecone (`IVectorStoreService`) → archives stale vectors for superseded versions. Each step is logged with a numbered `Paso N/7` trace — keep that pattern when touching this pipeline, it's relied on for debugging ingestion issues.
4. `QnaController.Ask` (`POST /api/qna/ask`) — embeds the user's question, does a filtered similarity search in Pinecone (scoped by `EmpresaId`/`FaenaId`/optional equipment/component), and if chunks are found calls `ILLMService.GenerateAnswerAsync` with a fixed Spanish system prompt (strict no-hallucination / safety-first / short-sentence rules for field technicians) plus the retrieved chunks and chat history. Zero retrieved chunks short-circuits before calling the LLM.

`ILLMService` has two implementations: `OpenAILLMService` (wired in `Program.cs`) and `StubLLMService` (deterministic, for tests/offline dev) — swap via DI registration, don't branch inside callers.

### Mobile app (Android)

`src/DocuMaint.Android` (package `com.example`) is a single-Activity Kotlin/Jetpack Compose app. Key conventions:

- **Networking**: Retrofit + Moshi (`data/network/ApiService.kt`, `RetrofitFactory`); base URL is `http://10.0.2.2:5023/` for the Android emulator talking to a locally-run backend.
- **State/DI**: manual MVVM, no DI framework — `StateFlow`-based ViewModels (`viewmodels/ViewModels.kt`) instantiated once at Activity scope in `MainActivity.kt`. Most ViewModels are created *before* login, so they reactively re-fetch via `SessionManager.instance.currentUser.collect { user -> if (user != null) ... }` in `init{}` rather than fetching once at construction — a ViewModel that fetches unconditionally in `init{}` will silently no-op (empty token) and never retry after real login.
- **Local persistence**: Room (`data/local/`) — chat history and downloaded-manual cache, both scoped per-user (`userEmail` column/composite key) so switching accounts on the same device doesn't leak data across sessions.
- **Auth/session/connectivity**: `SessionManager` (singleton) holds the current user (JWT + roles + sites) and connectivity state (`isOnline`/`isWifi`, via `ConnectivityObserver`); `LibraryViewModel` auto-downloads newly-approved manuals when on Wi-Fi, tracking a per-user last-sync cursor (`SyncPreferences`).
- **Navigation**: single `NavHost` in `MainActivity.kt`, routes navigated with a consistent `popUpTo(ROUTE_DASHBOARD){saveState=true} + launchSingleTop=true + restoreState=true` pattern (bottom nav tabs and drawer items) — a bare `navController.navigate(route)` without those options duplicates back-stack entries and can leave the user unable to navigate away.
- **Design system**: `ui/screens/GlassComponents.kt` — a dark/light "glassmorphism" theme (`GlassCard`, `GlassButton`, `GlassTextField`, `GlassDialogContainer`/`GlassAlertDialog` for modals, `GlassListSkeleton`/`GlassMetricCardSkeleton` for loading states). Reuse these rather than hand-rolling `Card`/`AlertDialog` styling per screen.
- **Role-based screens**: Dashboard renders a different layout for admin-ish roles (`AdminDocumentos`/`ValidadorDocumentos`/`AdminEmpresa`/`SysAdmin`) vs. the operational Técnico/VisualizadorDocumento view; Administración (Empresas/Faenas/Usuarios) is SysAdmin/AdminEmpresa-only and hidden from the drawer otherwise.

### Conventions to preserve

- Domain/DTO/route vocabulary is Spanish (`Empresa`, `Faena`, `Documento`, `Equipo`, `Componente`, `Aprobar`/`Rechazar`) even though code comments and identifiers mix Spanish and English — match existing naming per file rather than translating.
- Entities are immutable-ish from the outside: mutate via named methods (`Aprobar`, `Archivar`, `MarcarModificado`, ...), not public setters.
- Mutating multi-step operations that touch more than one aggregate (upload, approve) run inside an explicit EF `Database.BeginTransactionAsync` block.
- AutoMapper (`DocuMaintProfile`) maps entities → DTOs; FluentValidation validators live under `Application/Validators` and are auto-registered (`AddValidatorsFromAssembly` + `AddFluentValidationAutoValidation`).
- Controllers derive from `BaseController` (`GetUsuarioId()` helper) and pull `EmpresaId`/`FaenaId` straight from claims rather than trusting a body/query param.
