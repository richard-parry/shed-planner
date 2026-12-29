# Detailed Developer Guide: `shed-planner-jsf`

This guide documents every production class (**131 Java types** across 5 packages), Facelets view (**9 `.xhtml` files**), and client-side JS module (**3 `.js` files**) in `shed-planner-jsf`, tracing each end-to-end UI and backend-client process. For a high-level overview, see [DEV_GUIDE.md](DEV_GUIDE.md).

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
| `shed.services.planner-read-timeout-seconds` | `SHED_PLANNER_READ_TIMEOUT_SECONDS` | `600` | Read timeout for `plannerRestClient` (sized for 4-view LocalAI image generation) |
| `joinfaces.faces.project-stage` | — | `Development` | Jakarta Faces runtime stage |
| `management.endpoints.web.exposure.include` | — | `health` | Exposes `/actuator/health` |

---

## 2. Complete Class Catalog (131 Types)

### `com.shedplanner.jsf` (1)
- `JsfApplication` — `@SpringBootApplication`, `@EnableConfigurationProperties({ServiceClientProperties, JsfLookupProperties, H2ConsoleProperties})`.

### `com.shedplanner.jsf.config` (6)
- `ServiceClientProperties` (record) — `authBaseUrl`, `commonAuthBaseUrl`, `commonAuthEnabled`, `authFallbackEnabled`, `plannerBaseUrl`, `plannerReadTimeoutSeconds` (default `600`, `effectiveCommonAuthBaseUrl()`, `effectivePlannerReadTimeoutSeconds()`).
- `H2ConsoleProperties` (record) — `cookieSecure`, `authConsoleBaseUrl`, `plannerConsoleBaseUrl`, `dataDir` (`effectiveDataDir()` trims trailing `/` except root `/`, defaults blank/null to `"./data"`).
- `JsfLookupProperties` (record) — `formOptions` (defaults blank/null to `classpath:lookups/shed-form-options.yml`).
- `RestClientConfig` (`@Configuration`) — exposes qualified `commonAuthRestClient` (`3s` connect / `5s` read), `authRestClient` (legacy fallback), and `plannerRestClient` (`15s` connect timeout, `effectivePlannerReadTimeoutSeconds()` read timeout).
- `ViewRedirectController` (`@Controller`) — `GET /` → `redirect:/login.xhtml`.
- `YamlLookupLoader` (final utility) — `loadClasspath` / `load(Resource, Class<T>)` via `YamlMapFactoryBean` + Jackson.

### `com.shedplanner.jsf.client` (7)
- `RemoteServiceException` (`RuntimeException`) — carries `int statusCode`.
- `AuthServiceClient` (`@Component`) — `login`, `register`, `exchangeSsoCode`.
- `PlannerServiceClient` (`@Component`) — `listProjects`, `previewProject`, `createProject`, `getProject`, `updateProject`, `updateChecklistItem`.
- `GeminiServiceClient` (`@Component`) — `getKeyStatus`, `saveApiKey`, `updateAiProviderPreference`, `deleteApiKey`, `getProjectVisual` (`204` → `Optional.empty()`), `generateProjectVisual`, `deleteProjectVisual`, `getProjectPriceCheck`, `runProjectPriceCheck`, `deleteProjectPriceCheck`.
- `ProjectCoachClient` (`@Component`) — `getConversation`, `askQuestion`, `clearConversation`.
- `ProjectAiAdvisorClient` (`@Component`) — `getDesignAudit`/`runDesignAudit`/`deleteDesignAudit`, `getMaterialSubstitutions`/`runMaterialSubstitutions`/`deleteMaterialSubstitutions`, `getWeekendSchedule`/`runWeekendSchedule`/`deleteWeekendSchedule`, `getPlanningExplainer`/`runPlanningExplainer`/`deletePlanningExplainer`.
- `AdminCatalogClient` (`@Component`) — `listSuppliers`, `createSupplier`, `updateSupplier`, `deleteSupplier`, `listMaterials`, `createMaterial`, `updateMaterial`, `deleteMaterial`.

### `com.shedplanner.jsf.dto` (55 Immutable Java Records)
- **Auth (3)**: `LoginRequest`, `RegisterRequest`, `AuthResponse`.
- **Projects, Preview & Engineering (19)**: `ProjectParameterDto`, `CreateProjectRequest`, `ProjectSummaryDto`, `ProjectDetailDto`, `ProjectPreviewRequest`, `ProjectPreviewDto`, `PreviewCostCategoryDto`, `PreviewPlanningStatusDto`, `MaterialItemDto`, `BuildStageDto`, `StageMaterialDto`, `StageDiagramDto`, `CutListItemDto`, `StockCuttingBarDto`, `StockCutSegmentDto`, `Shed3dGeometryDto`, `ShedOpeningDto`, `OpeningValidationIssueDto`, `StructuralCheckDto`.
- **UK Planning & Checklist (5)**: `UkPlanningAssessmentDto`, `PlanningRuleCheckDto`, `DiyChecklistDto`, `ChecklistItemDto`, `UpdateChecklistItemRequest`.
- **AI Jobs, Settings & Concept Visuals (7)**: `AiJobStatusDto`, `GeminiKeyStatusDto` (7 fields), `SaveGeminiKeyRequest`, `UpdateAiProviderRequest`, `GenerateVisualRequest`, `ProjectVisualDto`, `ProjectVisualViewDto`.
- **Live UK Material Price Check (4)**: `CheckPricesRequest`, `ProjectPriceCheckDto`, `MaterialPriceComparisonDto`, `PriceCitationDto`.
- **AI Shed Build Coach (3)**: `CoachQuestionRequest`, `ProjectCoachConversationDto`, `CoachMessageDto`.
- **Dual-Provider AI Advisors (10)**: `DesignAuditReportDto`, `DesignAuditFindingDto`, `MaterialSubstitutionRequest`, `MaterialSubstitutionReportDto`, `MaterialSubstitutionOptionDto`, `WeekendScheduleRequest`, `WeekendScheduleReportDto`, `BuildScheduleSessionDto`, `PlanningExplainerRequest`, `PlanningExplainerReportDto`.
- **Admin Catalog (4)**: `SupplierDto`, `SaveSupplierRequest`, `CatalogMaterialDto`, `SaveCatalogMaterialRequest`.

### `com.shedplanner.jsf.web` (62 Types)
- **Session, Auth & Notifications (5)**: `UserSessionBean` (`@SessionScope`, `"userSession"`), `AuthBean` (`@RequestScope`, `"authBean"`), `SsoController` (`@Controller`, `GET /sso`), `FacesNotifier` (interface), `JsfFacesNotifier` (`@Component`).
- **Form Options, Wizard, Creation, Editing & Preview (22)**: `ShedOptionInfo`, `FormOptionsData`, `FormOptionsStartupLoader`, `ShedFormOptions`, `ShedWizardPresets`, `ShedSilhouetteSvgs`, `ProjectWizardBean`, `WizardDimensionBean`, `WizardNameState`, `DimensionUnitConverter`, `DimensionFormatSupport`, `MaterialsAndFinishForm`, `FinishColourOption`, `OpeningsAndRoofForm`, `ManualOpeningEntry`, `DoorOptionSupport`, `CreateProjectBean`, `ProjectTemplateBean`, `ProjectPreviewBean`, `PreviewSummaryFormatter`, `ProjectEditSupport`, `ProjectNameSuggester`.
- **Projects, Comparison, Plan, Engineering & Checklist (11)**: `ProjectsBean`, `ProjectComparisonSupport`, `ProjectPlanBean`, `ProjectEngineeringBean`, `MaterialGroupingSupport`, `StockCuttingBarSupport`, `ShedGeometryJsonSupport`, `PlanInstructionParser`, `PlanSummaryFormatter`, `SvgDataUriHelper`, `ProjectChecklistBean`.
- **AI Features, Provider Support & Async Jobs (10)**: `AiAsyncJobTracker` (`@Component`), `AiProviderUiSupport` (utility), `ProjectAiAsyncController` (`@RestController`), `ProjectAiAdvisorAsyncController` (`@RestController`), `ProjectVisualBean`, `VisualGallerySupport`, `ProjectPriceCheckBean`, `ProjectCoachBean`, `ProjectAiAdvisorBean`, `GeminiSettingsBean`.
- **CSV Export Pipeline (2)**: `ProjectPlanCsvController` (`@Controller`), `ProjectPlanCsvExporter` (utility).
- **PDF Export Pipeline (9)**: `ProjectPlanPdfController` (`@Controller`), `ProjectPlanPdfRenderer` (`@Component`), `ProjectPlanPdfHtmlBuilder` (`@Component`), `PdfHtmlSupport`, `PdfVisualAndPlanningRenderer`, `PdfVisualCollector`, `PdfPlanningSectionRenderer`, `PdfStagesSectionRenderer`, `PdfGenerationException`.
- **Admin UI (3)**: `AdminCatalogBean`, `AdminMaterialBean`, `AdminDbBean`.

---

## 3. Facelets `.xhtml` & Client-Side JS Inventory

### Facelets Views (`src/main/resources/META-INF/resources/`)
| File | Backing Beans | Purpose |
| :--- | :--- | :--- |
| `templates/layout.xhtml` | `userSession`, `authBean` | Shared shell, `<details>` hamburger nav (**AI & Gemini Settings**; admin links gated by `userSession.admin`), brand link, logout, `<h:messages>` |
| `login.xhtml` | `authBean` | Sign-in form (`loginForm`) |
| `register.xhtml` | `authBean` | Account creation form (`registerForm`) |
| `projects.xhtml` | `projectsBean`, `userSession` | Project grid with elevation previews, Edit links, and side-by-side comparison (`ProjectComparisonSupport`) |
| `new-project.xhtml` | `createProjectBean`, `projectWizardBean`, `wizardDimensionBean`, `materialsAndFinishForm`, `openingsAndRoofForm`, `projectTemplateBean`, `projectPreviewBean` | 4-step split-screen wizard (*Style & Base*, *Size & Orientation*, *Openings*, *Materials & Planning*), presets, unit toggle, template cloning, live 3D/elevation/cost/planning preview, and **Edit Mode** (`?edit=<id>`) |
| `project-plan.xhtml` | `projectPlanBean`, `projectEngineeringBean`, `projectVisualBean`, `projectPriceCheckBean`, `projectCoachBean`, `projectAiAdvisorBean`, `projectChecklistBean` | 5-tab build plan (*Design & Visuals*, *Materials & Cost*, *Cut List*, *Planning & Engineering*, *Build Guide & Coach*) with 3D viewer, async AI cards, grouped BOM, cutting bars, structural screening, UK planning, DIY checklist, CSV/PDF exports, and 5-stage diagrams |
| `gemini-settings.xhtml` | `geminiSettingsBean` | Personal Gemini API key save/delete, **AI Provider Preference** (`AUTO`/`LOCALAI`/`GEMINI`), and LocalAI image/text model status |
| `admin-suppliers.xhtml` | `adminCatalogBean`, `adminMaterialBean` | Admin CRUD for suppliers and catalog materials |
| `admin-db.xhtml` | `adminDbBean`, `userSession` | Admin H2 console launcher with dynamic JDBC URLs and hidden JWT POST form |

### Client-Side JavaScript Assets (`src/main/resources/static/js/`)
| File | Public Surface / Role |
| :--- | :--- |
| `shed-3d-viewer.js` | Interactive 3D shed viewer used in both the `new-project.xhtml` live preview and `project-plan.xhtml` Tab 1, plus view-tab switching (`3d`, `front`, `side`, `floor`). |
| `plan-ai-async.js` | Exposes `window.ShedAiAsync` (shared DOM helpers, `safeHttpUrl`, `safeImageDataUri`, polling loop at `1500ms`, timer cleanup on `beforeunload`) and drives non-blocking async UX for **Concept Visuals**, **Live UK Material Price Check**, and **AI Shed Build Coach**. |
| `plan-ai-advisors.js` | Companion renderers consuming `window.ShedAiAsync` for **Design Audit**, **Material Substitutions**, **Weekend Build Schedule**, and **Plain-English Planning & Structural Explainer** (including copyable Neighbour Courtesy Note). |

---

## 4. Process-by-Process Class-Level Walkthroughs

### 4.1 Startup, Properties Binding & Form Options Loading
1. `JsfApplication` binds `ServiceClientProperties`, `JsfLookupProperties`, and `H2ConsoleProperties`.
2. `ShedFormOptions.DATA` eagerly loads classpath `lookups/shed-form-options.yml` so unit tests work without a Spring context.
3. On Spring startup, `FormOptionsStartupLoader` resolves `shed.lookups.form-options` via `ResourceLoader` and updates `ShedFormOptions.DATA`.
4. `RestClientConfig` builds `commonAuthRestClient` (`3s` connect / `5s` read), `authRestClient` (legacy fallback), and `plannerRestClient` (`15s` connect timeout, `effectivePlannerReadTimeoutSeconds()` default **`600s`** read timeout).

### 4.2 Root Redirect, Auth & Session Lifecycle
- **`GET /`**: `ViewRedirectController.redirectToLogin()` → `"redirect:/login.xhtml"`.
- **Login (`login.xhtml`) / Register (`register.xhtml`)**: `AuthBean` → `AuthServiceClient` (`/api/v1/auth/login` or `/register` on `common-auth`) → `UserSessionBean.login(AuthResponse)` → `/projects.xhtml`.
- **SSO (`GET /sso?code=...`)**: `SsoController` → `AuthServiceClient.exchangeSsoCode(code)` → `UserSessionBean.login` → `/projects.xhtml` (or `/login.xhtml` on failure).
- **Logout (`layout.xhtml`)**: `AuthBean.logout()` → clears session & `SHED_H2_TOKEN` cookie (`Secure=${shed.h2.cookie-secure}`) → `/login.xhtml`.
- **Admin detection**: `UserSessionBean.isAdmin()` checks `isLoggedIn() && adminUsername.equals(username)`.

### 4.3 Projects Dashboard, Comparison & Template Cloning
- **`projects.xhtml`**: `ProjectsBean.init()` fetches `GET /api/projects` via `PlannerServiceClient`, encodes elevation SVGs via `SvgDataUriHelper`, and exposes side-by-side comparison helpers via `ProjectComparisonSupport` plus Edit links to `/new-project.xhtml?edit=<id>`.
- **Template Cloning (`new-project.xhtml`)**: `ProjectTemplateBean.loadFromExistingProject` fetches a selected project and applies its parameters via `CreateProjectBean.applyParameters` without overwriting `name`/`description`.

### 4.4 4-Step Design Wizard, Live Preview & Edit Mode (`new-project.xhtml`)
1. `ProjectWizardBean` tracks the active step across **4 steps**:
   - Step 1: *Style & Base* (presets via `ShedWizardPresets`, silhouette SVGs via `ShedSilhouetteSvgs`, roof/base selection)
   - Step 2: *Size & Orientation* (`WizardDimensionBean`, metric/imperial toggle via `DimensionUnitConverter` & `DimensionFormatSupport`, front-wall/fall orientation)
   - Step 3: *Openings* (`OpeningsAndRoofForm`, `ManualOpeningEntry`, `DoorOptionSupport` for timber & uPVC openings)
   - Step 4: *Materials & Planning* (`MaterialsAndFinishForm`, `FinishColourOption`, insulation/lining, UK planning fields, `WizardNameState`, `ProjectNameSuggester`)
2. `ProjectPreviewBean` calls `POST /api/projects/preview` via `PlannerServiceClient` and formats summary metrics (`PreviewSummaryFormatter`), front/side/floor SVGs, opening validation warnings, and 3D geometry JSON (`ShedGeometryJsonSupport`).
3. **Edit Mode (`?edit=<id>`)**: `ProjectEditSupport` loads the existing project parameters into the wizard forms so saving calls `PUT /api/projects/{id}` instead of `POST /api/projects`.

### 4.5 5-Tab Project Plan View (`project-plan.xhtml`)
1. `<f:viewParam name="id" value="#{projectPlanBean.projectId}"/>` + `<f:viewAction action="#{projectPlanBean.init}"/>` loads `ProjectDetailDto`.
2. Sections are organized into **5 tabs**:
   - **Tab 1 (`panel-design`, *Design & Visuals*)**: interactive 3D viewer (`ShedGeometryJsonSupport` + `shed-3d-viewer.js`), front/side SVGs, 4-view Concept Visualizer (`ProjectVisualBean`), and **AI Design & Cost-Optimization Audit** (`ProjectAiAdvisorBean`).
   - **Tab 2 (`panel-materials`, *Materials & Cost*)**: grouped BOM (`MaterialGroupingSupport`), CSV export link, **Live UK Material Price Check** (`ProjectPriceCheckBean`), and **Catalog-Grounded Material Substitution Advisor** (`ProjectAiAdvisorBean`).
   - **Tab 3 (`panel-cutlist`, *Cut List*)**: cut schedule, CSV export link, and visual timber stock cutting bars (`StockCuttingBarSupport`).
   - **Tab 4 (`panel-planning`, *Planning & Engineering*)**: UK GPDO Class E assessment, structural C24 screening (`ProjectEngineeringBean`), and **Plain-English Planning & Structural Explainer** with copyable Neighbour Courtesy Note (`ProjectAiAdvisorBean`).
   - **Tab 5 (`panel-build`, *Build Guide & Coach*)**: DIY checklist (`ProjectChecklistBean`), 5-stage instructions (`PlanInstructionParser`, `PlanSummaryFormatter`) with Base64 SVG diagrams, **AI Shed Build Coach** (`ProjectCoachBean`), and **Personalized Weekend Build Schedule** (`ProjectAiAdvisorBean`).
3. **Jakarta EL Pitfall (`var="buildSession"`)**: Inside `<ui:repeat>` loops in Facelets (such as the Weekend Build Schedule sessions list), never use `var="session"` — Jakarta EL resolves `session` to the implicit `HttpSession` (`StandardSessionFacade`), throwing `Method not found`. `project-plan.xhtml` uses `var="buildSession"`.

### 4.6 Interactive DIY Checklist (`checklistForm`)
- Optimistically toggles `.checklist-item-done`, posts `itemKey`/`completed` via hidden inputs and Ajax to `ProjectChecklistBean.toggleItem()` (`PUT /api/projects/{id}/checklist`), and re-renders `checklistProgress`.

### 4.7 Non-Blocking Async AI Job Pipeline
- **`AiAsyncJobTracker`** (`@Component`) runs async tasks on a bounded pool of **4 daemon threads** (`shed-ai-async-*`), retaining completed/failed jobs for **10 minutes** (capped at **200** entries) and enforcing project + username scoping on every poll.
- **`ProjectAiAsyncController`** (`/projects/{projectId}/ai`):
  - `POST /visual` (`202`), `DELETE /visual` (`204`)
  - `POST /price-check` (`202`), `DELETE /price-check` (`204`)
  - `POST /coach` (`202`), `DELETE /coach` (`204`)
  - `GET /jobs/{jobId}` (`200 AiJobStatusDto` or `404`)
- **`ProjectAiAdvisorAsyncController`** (`/projects/{projectId}/ai`):
  - `POST`/`DELETE` for `/design-audit`, `/substitutions`, `/schedule`, and `/planning-explainer` (all sharing `AiAsyncJobTracker` and polled through `GET /projects/{projectId}/ai/jobs/{jobId}`).
- Browser scripts `plan-ai-async.js` (`window.ShedAiAsync`) and `plan-ai-advisors.js` submit JSON, poll every `1500ms`, sanitize URLs/data URIs, and update the DOM cleanly.

### 4.8 Concept Visuals, Live Price Check, Build Coach & 4 AI Advisors
- **`AiProviderUiSupport`** provides consistent provider labels and availability flags across `ProjectVisualBean`, `ProjectCoachBean`, and `ProjectAiAdvisorBean` (honoring `AUTO`, `LOCALAI`, and `GEMINI`).
- **`ProjectVisualBean`** displays all 4 views (2 exterior + 2 interior) returned by either Gemini or LocalAI; `VisualGallerySupport` whitelists `image/png`, `image/jpeg`, and `image/webp`.
- **`ProjectPriceCheckBean`** runs Gemini-grounded Live UK Material Price Checks (requires a saved Gemini API key regardless of preference).
- **`ProjectCoachBean`** wraps `ProjectCoachClient` for stateful Q&A (Gemini Interactions or LocalAI `/v1/chat/completions`).
- **`ProjectAiAdvisorBean`** wraps `ProjectAiAdvisorClient` to load/run/clear all 4 advisor reports and preserves JSF postback compatibility.

### 4.9 AI & Gemini Settings (`gemini-settings.xhtml`)
- `GeminiSettingsBean.init()` eagerly loads the 7-field `GeminiKeyStatusDto` (`GET /api/gemini-settings`).
- `saveKey()` (`PUT /api/gemini-settings`) saves/encrypts the personal Gemini key; `deleteKey()` (`DELETE /api/gemini-settings`) removes it.
- `saveProviderPreference()` (`PUT /api/gemini-settings/provider`) persists `AUTO`, `LOCALAI`, or `GEMINI`.

### 4.10 CSV Export Pipeline
- `ProjectPlanCsvController` serves:
  - `GET /projects/{projectId}/materials.csv` (`shed-materials-<slug>.csv`)
  - `GET /projects/{projectId}/cut-list.csv` (`shed-cut-list-<slug>.csv`)
- Verifies session login (`302` → `/login.xhtml`), validates UUID (`400`), loads `ProjectDetailDto`, generates formula-safe UTF-8 CSV bytes via `ProjectPlanCsvExporter`, and sends `X-Content-Type-Options: nosniff` and `Cache-Control: no-store`.

### 4.11 PDF Export Pipeline (`GET /projects/{projectId}/pdf`)
- `ProjectPlanPdfController` fetches `ProjectDetailDto` (and best-effort `ProjectVisualDto`), then `ProjectPlanPdfRenderer` renders XHTML from `ProjectPlanPdfHtmlBuilder` + inlined `/pdf/plan-pdf.css` through OpenHTMLtoPDF + `BatikSVGDrawer`:
  - Elevations & concept visual (`PdfVisualAndPlanningRenderer`, `PdfVisualCollector`; skips WebP with a note)
  - UK planning assessment & structural C24 checks (`PdfPlanningSectionRenderer.appendUkPlanningAssessment` and `appendStructuralChecks`)
  - Parameters, materials + total cost, cut list, DIY checklist, and 5 build stages with SVG diagrams (`PdfStagesSectionRenderer`)
  - `resolveDataUriOnly` blocks all non-`data:` URIs.

### 4.12 Admin UI (`admin-suppliers.xhtml`, `admin-db.xhtml`)
- **`admin-suppliers.xhtml`**: `AdminCatalogBean` and `AdminMaterialBean` manage suppliers and catalog materials via `AdminCatalogClient` (guarded by `userSession.admin`).
- **`admin-db.xhtml`**: `AdminDbBean` resolves browser-facing H2 console links via `H2ConsoleProperties` and posts the hidden `token` to `POST /h2-console-auth`.

### 4.13 HTTP Client Error Handling
All **6 HTTP clients** (`AuthServiceClient`, `PlannerServiceClient`, `GeminiServiceClient`, `ProjectCoachClient`, `ProjectAiAdvisorClient`, `AdminCatalogClient`) catch `RestClientResponseException` and `RestClientException` and wrap them in `RemoteServiceException(statusCode, message, ex)`.

---

## 5. Contract, Integration Tests & Javadoc Standards

- **Unit Tests for `common-auth`**: `AuthServiceClientTest`, `SsoControllerTest`.
- **Consumer Contract Tests (`com.shedplanner.jsf.contract`)**:
  - `PlannerServiceClientContractTest` (`shed-planner-service:+:stubs:0`)
  - `GeminiServiceClientContractTest` (`shed-planner-service:+:stubs:0`)
  - `ProjectCoachClientContractTest` (`shed-planner-service:+:stubs:0`)
  - `ProjectAiAdvisorClientContractTest` (`shed-planner-service:+:stubs:0`)
  - `AuthServiceClientContractTest` (legacy fallback: `shed-planner-auth:+:stubs:0`)
- **Integration Tests (9)**: `JsfSmokeIntegrationTest`, `NewProjectWizardIntegrationTest`, `EditProjectPostbackIntegrationTest`, `ProjectPlanPdfIntegrationTest`, `ProjectPlanPriority3IntegrationTest`, `ProjectVisualPostbackIntegrationTest`, `ProjectPriceCheckPostbackIntegrationTest`, `ProjectCoachPostbackIntegrationTest`, `ProjectAiAdvisorRenderIntegrationTest`.
- **Javadocs**: All non-trivial Java methods include Javadocs describing use and implementation. Verify with `mvn -pl shed-planner-jsf javadoc:javadoc -Dshow=private -DfailOnError=true` (quote `-D...` flags in PowerShell).
