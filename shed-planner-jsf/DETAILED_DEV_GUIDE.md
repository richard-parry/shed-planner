# Detailed Developer Guide: `shed-planner-jsf`

This guide documents every production class (**70 Java types** across 5 packages) and Facelets view (**9 `.xhtml` files**) in `shed-planner-jsf`, tracing each end-to-end UI and backend-client process. For a high-level overview, see [DEV_GUIDE.md](DEV_GUIDE.md).

---

## 1. Runtime Configuration (`application.yml`)

| Property | Env Var | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `server.port` | — | `8080` | Embedded Tomcat HTTP port |
| `shed.admin.username` | `SHED_ADMIN_USERNAME` | `admin` | Username shown admin menu links and permitted on `/admin-*.xhtml` |
| `shed.lookups.form-options` | `SHED_LOOKUP_FORM_OPTIONS` | `classpath:lookups/shed-form-options.yml` | Externalized form options & tooltip catalog |
| `shed.h2.cookie-secure` | `SHED_H2_COOKIE_SECURE` | `false` | `Secure` flag when clearing `SHED_H2_TOKEN` on logout |
| `shed.h2.auth-console-base-url` | `SHED_H2_AUTH_BASE_URL` | `${shed.services.auth-base-url}` | Legacy fallback Auth H2 console base URL override |
| `shed.h2.planner-console-base-url` | `SHED_H2_PLANNER_BASE_URL` | `${shed.services.planner-base-url}` | Browser-facing Planner H2 console base URL override |
| `shed.h2.data-dir` | `SHED_DATA_DIR` | `./data` | Data dir displayed in JDBC URLs (e.g., `/app/data` when overridden in containers) |
| `shed.services.common-auth-base-url` | `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL for the external [`common-auth`](https://github.com/richard-parry/auth-service) service |
| `shed.services.common-auth-enabled` | `COMMON_AUTH_ENABLED` | `true` | Enables `common-auth` as the primary authentication service |
| `shed.services.auth-fallback-enabled` | `SHED_AUTH_FALLBACK_ENABLED` | `false` | Optional legacy auth fallback toggle |
| `shed.services.auth-base-url` | `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback Auth service URL (only used if `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`) |
| `shed.services.planner-base-url` | `SHED_PLANNER_BASE_URL` | `http://localhost:8082` | Server-to-server Planner service URL |
| `shed.services.planner-read-timeout-seconds` | `SHED_PLANNER_READ_TIMEOUT_SECONDS` | `300` | Read timeout for `plannerRestClient` (sized for AI image generation) |
| `joinfaces.faces.project-stage` | — | `Development` | Jakarta Faces runtime stage |
| `management.endpoints.web.exposure.include` | — | `health` | Exposes `/actuator/health` |

---

## 2. Complete Class Catalog (70 Types)

### `com.shedplanner.jsf` (1)
- `JsfApplication` — `@SpringBootApplication`, `@EnableConfigurationProperties({ServiceClientProperties, JsfLookupProperties, H2ConsoleProperties})`.

### `com.shedplanner.jsf.config` (6)
- `ServiceClientProperties` (record) — `authBaseUrl`, `commonAuthBaseUrl`, `commonAuthEnabled`, `authFallbackEnabled`, `plannerBaseUrl`, `plannerReadTimeoutSeconds` (default `300`, `effectiveCommonAuthBaseUrl()`, `effectivePlannerReadTimeoutSeconds()`).
- `H2ConsoleProperties` (record) — `cookieSecure`, `authConsoleBaseUrl`, `plannerConsoleBaseUrl`, `dataDir` (`effectiveDataDir()` trims trailing `/` except root `/`, defaults blank/null to `"./data"`).
- `JsfLookupProperties` (record) — `formOptions` (defaults blank/null to `classpath:lookups/shed-form-options.yml`).
- `RestClientConfig` (`@Configuration`) — exposes qualified `commonAuthRestClient` (`3s` connect / `5s` read), `authRestClient` (legacy fallback), and `plannerRestClient` (`15s` connect timeout, `effectivePlannerReadTimeoutSeconds()` read timeout).
- `ViewRedirectController` (`@Controller`) — `GET /` → `redirect:/login.xhtml`.
- `YamlLookupLoader` (final utility) — `loadClasspath` / `load(Resource, Class<T>)` via `YamlMapFactoryBean` + Jackson.

### `com.shedplanner.jsf.client` (5)
- `RemoteServiceException` (`RuntimeException`) — carries `int statusCode`.
- `AuthServiceClient` (`@Component`, `commonAuthRestClient` + optional legacy `authRestClient`) — `login`, `register`, `exchangeSsoCode`.
- `PlannerServiceClient` (`@Component`, `plannerRestClient`) — `listProjects`, `createProject`, `getProject`, `updateChecklistItem`.
- `GeminiServiceClient` (`@Component`, `plannerRestClient` + `ObjectMapper`) — `getKeyStatus`, `saveApiKey`, `deleteApiKey`, `getProjectVisual` (`204` → `Optional.empty()`), `generateProjectVisual`, `deleteProjectVisual`.
- `AdminCatalogClient` (`@Component`, `plannerRestClient`) — `listSuppliers`, `createSupplier`, `updateSupplier`, `deleteSupplier`, `listMaterials`, `createMaterial`, `updateMaterial`, `deleteMaterial`.

### `com.shedplanner.jsf.dto` (26 Immutable Java Records)
- Auth (3): `LoginRequest`, `RegisterRequest`, `AuthResponse`.
- Projects & Plans (9): `ProjectParameterDto`, `CreateProjectRequest`, `ProjectSummaryDto`, `ProjectDetailDto`, `MaterialItemDto`, `BuildStageDto`, `StageMaterialDto`, `StageDiagramDto`, `CutListItemDto`.
- UK Planning & Checklist (5): `UkPlanningAssessmentDto`, `PlanningRuleCheckDto`, `DiyChecklistDto`, `ChecklistItemDto`, `UpdateChecklistItemRequest`.
- Gemini / Visuals (5): `GeminiKeyStatusDto`, `SaveGeminiKeyRequest`, `GenerateVisualRequest`, `ProjectVisualDto`, `ProjectVisualViewDto`.
- Admin Catalog (4): `SupplierDto`, `SaveSupplierRequest`, `CatalogMaterialDto`, `SaveCatalogMaterialRequest`.

### `com.shedplanner.jsf.web` (32 Types)
- **Session, Auth & Notifications (5)**: `UserSessionBean` (`@SessionScope`, `"userSession"`), `AuthBean` (`@RequestScope`, `"authBean"`), `SsoController` (`@Controller`, `GET /sso`), `FacesNotifier` (interface), `JsfFacesNotifier` (`@Component`, clears cookie with `shed.h2.cookie-secure`).
- **Form Options & Project Creation / Templates (8)**: `ShedOptionInfo` (record), `FormOptionsData` (record), `FormOptionsStartupLoader` (`@Component`), `ShedFormOptions` (utility + `AtomicReference<FormOptionsData>`), `OpeningsAndRoofForm` (`@RequestScope`, `"openingsAndRoofForm"`), `CreateProjectBean` (`@RequestScope`, `"createProjectBean"`, inner `DimensionsForm` & `UkPlanningForm`), `ProjectsBean` (`@RequestScope`, `"projectsBean"`), `ProjectTemplateBean` (`@RequestScope`, `"projectTemplateBean"`).
- **Plan Viewing & Checklist (4)**: `ProjectPlanBean` (`@RequestScope`, `"projectPlanBean"`, inner `InstructionLine`), `PlanInstructionParser` (utility), `SvgDataUriHelper` (utility), `ProjectChecklistBean` (`@RequestScope`, `"projectChecklistBean"`).
- **Visuals & Gemini Settings (3)**: `ProjectVisualBean` (`@RequestScope`, `"projectVisualBean"`, inner `VisualGalleryItem`), `VisualGallerySupport` (utility), `GeminiSettingsBean` (`@RequestScope`, `"geminiSettingsBean"`).
- **PDF Export Pipeline (9)**: `ProjectPlanPdfController` (`@Controller`), `ProjectPlanPdfRenderer` (`@Component`), `ProjectPlanPdfHtmlBuilder` (`@Component`), `PdfHtmlSupport`, `PdfVisualAndPlanningRenderer`, `PdfVisualCollector`, `PdfPlanningSectionRenderer`, `PdfStagesSectionRenderer`, `PdfGenerationException`.
- **Admin UI (3)**: `AdminCatalogBean` (`@RequestScope`, `"adminCatalogBean"`), `AdminMaterialBean` (`@RequestScope`, `"adminMaterialBean"`), `AdminDbBean` (`@RequestScope`, `"adminDbBean"`).

---

## 3. Facelets `.xhtml` Inventory (`src/main/resources/META-INF/resources/`)

| File | Backing Beans | Purpose |
| :--- | :--- | :--- |
| `templates/layout.xhtml` | `userSession`, `authBean` | Shared shell, `<details>` hamburger nav (admin links gated by `userSession.admin`), brand link, logout button, global `<h:messages>` |
| `login.xhtml` | `authBean` | Sign-in form (`loginForm`) |
| `register.xhtml` | `authBean` | Account creation form (`registerForm`) |
| `projects.xhtml` | `projectsBean`, `userSession` | Project grid with Base64 SVG front/side elevation previews |
| `new-project.xhtml` | `createProjectBean`, `openingsAndRoofForm`, `projectTemplateBean` | Project wizard with template cloning, hover tooltips, live flat-roof preview, conditional windows, UK planning panel |
| `project-plan.xhtml` | `projectPlanBean`, `projectVisualBean`, `projectChecklistBean` | Elevations, UK planning report, concept visual gallery, parameters, materials BOM, cut list, interactive checklist, 5-stage build guide + diagrams |
| `gemini-settings.xhtml` | `geminiSettingsBean` | Personal Gemini API key save/delete + masked status + LocalAI fallback status |
| `admin-suppliers.xhtml` | `adminCatalogBean`, `adminMaterialBean` | Admin CRUD for suppliers and catalog materials |
| `admin-db.xhtml` | `adminDbBean`, `userSession` | Admin H2 console launchers with dynamic JDBC URLs and hidden JWT POST forms |

---

## 4. Process-by-Process Class-Level Walkthroughs

### 4.1 Startup, Properties Binding & Form Options Loading
1. `JsfApplication` binds `ServiceClientProperties`, `JsfLookupProperties`, and `H2ConsoleProperties`.
2. `ShedFormOptions.DATA` (`AtomicReference<FormOptionsData>`) eagerly loads classpath `lookups/shed-form-options.yml` so unit tests work without a Spring context.
3. On Spring startup, `FormOptionsStartupLoader` resolves `shed.lookups.form-options` via `ResourceLoader`, parses it with `YamlLookupLoader.load(...)`, and replaces `ShedFormOptions.DATA`.
4. `RestClientConfig` builds `commonAuthRestClient` (`3s` connect / `5s` read), `authRestClient` (legacy fallback), and `plannerRestClient` (`15s` connect timeout, `effectivePlannerReadTimeoutSeconds()` read timeout).

### 4.2 Root Redirect, Auth & Session Lifecycle
- **`GET /`**: `ViewRedirectController.redirectToLogin()` returns `"redirect:/login.xhtml"`.
- **Login (`login.xhtml`)**: `AuthBean.login()` → `AuthServiceClient.login(LoginRequest)` (`POST /api/v1/auth/login` on `common-auth` at `COMMON_AUTH_URL`, default `http://localhost:9000`) → `UserSessionBean.login(AuthResponse)` (stores `token`, `userId`, `username` in `@SessionScope`) → redirects to `/projects.xhtml?faces-redirect=true`. Errors show via `FacesNotifier.addError` with Flash `keepMessages=true`.
- **Register (`register.xhtml`)**: `AuthBean.register()` → `AuthServiceClient.register(RegisterRequest)` (`POST /api/v1/auth/register` on `common-auth`) → `UserSessionBean.login` → `/projects.xhtml`.
- **SSO (`GET /sso?code=...`)**: `SsoController.ssoLogin(code)` → `AuthServiceClient.exchangeSsoCode(code)` (`POST /api/v1/auth/sso-exchange` on `common-auth`) → `UserSessionBean.login` → redirects to `/projects.xhtml` (or `/login.xhtml` if missing/invalid).
- **Logout (`layout.xhtml`)**: `AuthBean.logout()` → `UserSessionBean.logout()` (clears strings to `""`) → `JsfFacesNotifier.clearCookie("SHED_H2_TOKEN", "/h2-console")` (emits expired HttpOnly `SameSite=Lax` cookie, `Max-Age=0`, `Secure=${shed.h2.cookie-secure}`) → `/login.xhtml`.
- **Admin detection**: `UserSessionBean.isAdmin()` checks `isLoggedIn() && adminUsername.equals(username)`.

### 4.3 Projects Dashboard & Template Cloning
- **`projects.xhtml`**: `<f:viewAction action="#{projectsBean.init}"/>` redirects if logged out, calls `PlannerServiceClient.listProjects(token)` (`GET /api/projects`), and converts `frontViewSvg`/`sideViewSvg` via `SvgDataUriHelper.toDataUri(...)` (`data:image/svg+xml;base64,...`).
- **Template Cloning (`new-project.xhtml`)**: Selecting an item in `projectTemplateBean.sourceProjectId` triggers `<f:ajax listener="#{projectTemplateBean.loadFromExistingProject}" render="projectParametersPanel"/>`:
  - Blank selection → `createProjectBean.resetParametersToDefaults()`.
  - UUID selection → `PlannerServiceClient.getProject(token, id)` → `createProjectBean.applyParameters(source.parameters())` (copies dimensions, materials, `OpeningsAndRoofForm`, and UK planning inputs without overwriting `name`/`description`).

### 4.4 Create Project Flow (`new-project.xhtml`)
1. `CreateProjectBean.init()` guards login; dropdown options and tooltip text come from `ShedFormOptions.options()` (`FormOptionsData`).
2. Ajax interactions:
   - Selecting `baseMaterial` / `roofType` updates tooltip cards (`baseMaterialTip`, `roofTypeTip`).
   - Selecting `"Flat Roof"` or changing `width`/`length`/`flatRoofFallDirection` re-renders `flatRoofOptionsPanel` using `ShedFormOptions.formatFlatRoofSummary(...)` (0.15m drop, clamped `1.5°–9.5°`).
   - Setting `includeWindows="Yes"` reveals `windowPlacementPanel`.
   - Toggling `ukPlanningCheck` reveals `ukPlanningOptionsPanel`.
3. `CreateProjectBean.createProject()` builds `List<ProjectParameterDto>` (delegating roof/opening parameters to `OpeningsAndRoofForm.appendTo(...)` and appending UK planning fields when enabled), calls `ShedFormOptions.submitProject(...)` → `PlannerServiceClient.createProject` (`POST /api/projects`), shows info toast(s) including the UK planning headline if enabled, and redirects to `/projects.xhtml?faces-redirect=true`.

### 4.5 Project Plan Viewing (`project-plan.xhtml`)
1. `<f:viewParam name="id" value="#{projectPlanBean.projectId}"/>` + `<f:viewAction action="#{projectPlanBean.init}"/>`.
2. Guards login (→ `/login.xhtml`), validates UUID (else error toast → `/projects.xhtml`), fetches `ProjectDetailDto` via `PlannerServiceClient.getProject`.
3. Helper methods:
   - `getTotalEstimatedCost()` → `PlanInstructionParser.totalEstimatedCost(project)`.
   - `toSvgDataUri(...)` → `SvgDataUriHelper` (requires `<svg` prefix, Base64-encodes to `data:image/svg+xml;base64,...`).
   - `parseInstructions(String)` → `PlanInstructionParser.parse(...)` classifies lines as `HEADING`, `BULLET`, `STEP`, or `PARAGRAPH`.
   - `getUkPlanningStatusCssClass()` maps status enum strings to `planning-banner-pass`, `planning-banner-advisory`, `planning-banner-fail`, or `planning-banner-neutral`.

### 4.6 Interactive DIY Checklist (`checklistForm`)
1. Inline JS `toggleChecklistItem(checkbox)` optimistically toggles `.checklist-item-done`, populates hidden inputs `checklistItemKey` and `checklistCompleted`, and clicks the hidden Ajax submit button `toggleChecklistBtn` (`execute="@form" render="checklistProgress"`).
2. `ProjectChecklistBean.toggleItem()` uses hidden `checklistProjectId` (falling back to `projectPlanBean.getProjectId()` because JSF postbacks omit `?id=`), calls `PlannerServiceClient.updateChecklistItem` (`PUT /api/projects/{id}/checklist`), stores returned `DiyChecklistDto`, and Ajax updates `checklistProgress` via `PlanInstructionParser.checklistProgressSummary(...)`.

### 4.7 Concept Visualization UI (`visualForm`)
1. `ProjectVisualBean` lazily loads `GeminiKeyStatusDto` (`GET /api/gemini-settings`) and `Optional<ProjectVisualDto>` (`GET /api/projects/{id}/visual`) via `GeminiServiceClient`.
2. Availability:
   - `isVisualGenerationAvailable()` = `status.configured() || status.localAiFallbackEnabled()`.
   - `isUsingLocalAiFallback()` = `!status.configured() && status.localAiFallbackEnabled()`.
3. `VisualGallerySupport.toGalleryItems(ProjectVisualDto)` converts multi-view `views` (or legacy single image) into `VisualGalleryItem(viewKey, label, category, dataUri)`, allowing only `image/png`, `image/jpeg`, `image/webp`. Split into `getExteriorViews()` and `getInteriorViews()`.
4. `visualForm` stays rendered when `facesContext.postback` is true and keeps `visualProjectId` in a hidden field.
5. `generateVisual()` calls `GeminiServiceClient.generateProjectVisual` (`POST /api/projects/{id}/visual`), posts info/error toast, and PRG-redirects to `/project-plan.xhtml?id=<uuid>&faces-redirect=true`. `deleteVisual()` calls `DELETE /api/projects/{id}/visual` and PRG-redirects back.

### 4.8 Gemini API Key Settings (`gemini-settings.xhtml`)
1. `GeminiSettingsBean.init()` checks login and eagerly fetches `GET /api/gemini-settings`; `getStatus()` also lazy-loads on postback so `deleteKeyBtn`'s `rendered` expression stays consistent during JSF decode.
2. `saveKey()` trims and submits `PUT /api/gemini-settings`, clears `apiKey` field, adds info toast, and redirects. `deleteKey()` calls `DELETE /api/gemini-settings`, refreshes status, clears `apiKey`, and redirects.

### 4.9 PDF Export Pipeline (`GET /projects/{projectId}/pdf`)
```text
GET /projects/{projectId}/pdf
  └─> ProjectPlanPdfController.downloadProjectPlanPdf(projectId)
        ├─> not logged in ──> 302 Location: /login.xhtml
        ├─> invalid UUID  ──> 400 Bad Request
        ├─> PlannerServiceClient.getProject(token, uuid)
        │     └─ 401 -> 302 login | 403 -> 403 | 404 -> 404 | other -> 503
        ├─> fetchVisualSafely: GeminiServiceClient.getProjectVisual(token, uuid)
        │     └─ swallows RemoteServiceException -> null (PDF still exports!)
        └─> ProjectPlanPdfRenderer.render(project, visual)
              ├─> ProjectPlanPdfHtmlBuilder.buildXhtml(project, visual)
              │     ├─> inlines /pdf/plan-pdf.css + escapes all text via PdfHtmlSupport.escapeXml
              │     ├─> PdfVisualAndPlanningRenderer.appendElevations  (PdfHtmlSupport.normalizeSvgRoot adds xmlns/width/height for Batik)
              │     ├─> PdfVisualAndPlanningRenderer.appendConceptVisual
              │     │     └─> PdfVisualCollector.collect (validates PNG/JPEG Base64; skips WebP with fallback note)
              │     ├─> PdfPlanningSectionRenderer.appendUkPlanningAssessment
              │     ├─> parameters, materials + total cost tfoot, cut list tables
              │     └─> PdfStagesSectionRenderer.appendChecklist & appendBuildStages (1- or 2-col SVG diagram grid)
              └─> OpenHTMLtoPDF PdfRendererBuilder (useFastMode, BatikSVGDrawer, resolveDataUriOnly blocks non-data: URIs)
                    └─> 200 OK (application/pdf, attachment; filename=shed-plan-<slug>.pdf, Cache-Control: no-store)
```

### 4.10 Admin Suppliers & Materials UI (`admin-suppliers.xhtml`)
- Runs `<f:viewAction action="#{adminCatalogBean.init}"/>` (guards login & `userSession.admin`, loads suppliers) and `<f:viewAction action="#{adminMaterialBean.init}"/>` (loads suppliers + materials).
- `AdminCatalogBean`: create/update (`editingSupplierId` toggles `POST` vs `PUT`), `editSupplier`, `cancelSupplierEdit`, `deleteSupplier` via `AdminCatalogClient`.
- `AdminMaterialBean`: parses `BigDecimal` unit cost & `UUID` supplier ID, create/update/edit/cancel/delete via `AdminCatalogClient`.

### 4.11 Admin H2 Database Console UI (`admin-db.xhtml`)
- `AdminDbBean.init()` checks `userSession.isLoggedIn()` (→ `/login.xhtml`) and `userSession.isAdmin()` (→ `/projects.xhtml` + error toast).
- `shed-planner-service` is the active H2 database in this repository (`jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE`), while the external [`common-auth`](https://github.com/richard-parry/auth-service) service manages its own database independently.
- Resolves browser-facing form action URLs via `H2ConsoleProperties`:
  - `getPlannerH2AuthUrl()` = `resolveConsoleBaseUrl(h2.plannerConsoleBaseUrl, services.plannerBaseUrl) + "/h2-console-auth"`
  - `getAuthH2AuthUrl()` = `resolveConsoleBaseUrl(h2.authConsoleBaseUrl, services.authBaseUrl) + "/h2-console-auth"` (legacy fallback launcher)
- Resolves displayed JDBC URLs via `h2ConsoleProperties.effectiveDataDir()`:
  - Default (`SHED_DATA_DIR=./data`): `jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE`
  - Overridden (e.g., `SHED_DATA_DIR=/app/data` in containers): `jdbc:h2:file:/app/data/shed-planner-service-db;AUTO_SERVER=TRUE`
- Submits two plain HTML `<form method="post" target="_blank">` forms with hidden `token="#{userSession.token}"`.

### 4.12 HTTP Client Error Handling
All 4 clients catch:
- `RestClientResponseException` → `RemoteServiceException(statusCode, message, ex)` (`GeminiServiceClient` extracts JSON `"message"` via Jackson; `AdminCatalogClient` parses `"message":"..."` substring; `AuthServiceClient`/`PlannerServiceClient` return fixed user-safe messages).
- `RestClientException` → `RemoteServiceException(503, "... unavailable", ex)`.

---

## 5. Contract & Integration Tests

- **Unit Tests for `common-auth` Integration**:
  - `AuthServiceClientTest` & `SsoControllerTest` — verify `common-auth` login, register, SSO exchange, and fallback behavior.
- **Consumer Contracts (`com.shedplanner.jsf.contract`)**:
  - `PlannerServiceClientContractTest` — `shed-planner-service:+:stubs:0` (`listProjects`, `createProject`, `getProject`, `updateChecklistItem`, `401` on empty token, `AdminCatalogClient.listSuppliers`/`listMaterials`).
  - `GeminiServiceClientContractTest` — `shed-planner-service:+:stubs:0` (`getKeyStatus`, `saveApiKey`, `deleteApiKey`, `getProjectVisual` with 4 views, `generateProjectVisual` with 4 views, `deleteProjectVisual`).
  - `AuthServiceClientContractTest` — retained for the legacy fallback client path (`shed-planner-auth:+:stubs:0`).
- **Integration Tests**: `JsfSmokeIntegrationTest`, `ProjectPlanPdfIntegrationTest`, `ProjectVisualPostbackIntegrationTest`.
