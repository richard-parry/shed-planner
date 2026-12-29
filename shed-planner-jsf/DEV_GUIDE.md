# Developer Guide: `shed-planner-jsf`

This guide gives a high-level overview of `shed-planner-jsf` (port `8080`), the Jakarta Faces 4.0 (JoinFaces) web front end for **Shed Planner**. For a class-by-class walkthrough of every page, backing bean, client, async AI controller, JS asset, and PDF/CSV rendering pipeline, see [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md).

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/jsf` (**131 Java types across 5 packages**):

```text
src/main/java/com/shedplanner/jsf/
  JsfApplication.java
  config/   6 types: ServiceClientProperties, H2ConsoleProperties, JsfLookupProperties,
            RestClientConfig, ViewRedirectController, YamlLookupLoader
  dto/      55 immutable Java record DTOs matching backend REST APIs + AiJobStatusDto
  client/   7 types: AuthServiceClient, PlannerServiceClient, GeminiServiceClient,
            ProjectCoachClient, ProjectAiAdvisorClient, AdminCatalogClient,
            RemoteServiceException
  web/      62 types:
            - Session & auth: UserSessionBean, AuthBean, SsoController, FacesNotifier, JsfFacesNotifier
            - Options, wizard, preview & edit: FormOptionsStartupLoader, FormOptionsData,
              ShedFormOptions, ShedOptionInfo, ShedWizardPresets, ShedSilhouetteSvgs,
              ProjectWizardBean, WizardDimensionBean, WizardNameState, DimensionUnitConverter,
              DimensionFormatSupport, MaterialsAndFinishForm, FinishColourOption,
              OpeningsAndRoofForm, ManualOpeningEntry, DoorOptionSupport, CreateProjectBean,
              ProjectTemplateBean, ProjectPreviewBean, PreviewSummaryFormatter,
              ProjectEditSupport, ProjectNameSuggester
            - Projects & plan: ProjectsBean, ProjectComparisonSupport, ProjectPlanBean,
              ProjectEngineeringBean, MaterialGroupingSupport, StockCuttingBarSupport,
              ShedGeometryJsonSupport, PlanInstructionParser, PlanSummaryFormatter,
              SvgDataUriHelper, ProjectChecklistBean
            - AI features & async jobs: AiAsyncJobTracker, AiProviderUiSupport,
              ProjectAiAsyncController, ProjectAiAdvisorAsyncController, ProjectVisualBean,
              VisualGallerySupport, ProjectPriceCheckBean, ProjectCoachBean,
              ProjectAiAdvisorBean, GeminiSettingsBean
            - CSV export: ProjectPlanCsvController, ProjectPlanCsvExporter
            - PDF export: ProjectPlanPdfController, ProjectPlanPdfRenderer,
              ProjectPlanPdfHtmlBuilder, PdfHtmlSupport, PdfVisualCollector,
              PdfVisualAndPlanningRenderer, PdfPlanningSectionRenderer,
              PdfStagesSectionRenderer, PdfGenerationException
            - Admin: AdminCatalogBean, AdminMaterialBean, AdminDbBean

src/main/resources/
  application.yml
  lookups/shed-form-options.yml    Externalized form dropdowns, tooltips & defaults
  pdf/plan-pdf.css                 A4 print stylesheet for OpenHTMLtoPDF
  static/js/
    shed-3d-viewer.js              Interactive 3D shed model & Front/Side/Floor view tabs
    plan-ai-async.js               Non-blocking async polling (window.ShedAiAsync) for visual, price check, coach
    plan-ai-advisors.js            Renderers for the 4 dual-provider AI advisors & copyable neighbour note
  META-INF/resources/
    templates/layout.xhtml         Shared shell (hamburger menu, header, logout, messages)
    resources/css/styles.css       Responsive UI & browser print styles
    login.xhtml                    Sign-in page
    register.xhtml                 Registration page
    projects.xhtml                 Project dashboard with SVG elevations, edit links & comparison
    new-project.xhtml              4-step split-screen wizard, live preview & edit mode
    project-plan.xhtml             5-tab build plan view (Design, Materials, Cut List, Planning, Build & Coach)
    gemini-settings.xhtml          Per-user Gemini API key, AI provider preference & LocalAI model status
    admin-suppliers.xhtml          Admin-only suppliers & materials catalog CRUD
    admin-db.xhtml                 Admin-only H2 database console launcher
```

## 2. Jakarta Faces (JSF), Wizard, Tabs, Async AI & Exports

- **JoinFaces**: Runs Jakarta Faces 4.0 inside a standard Spring Boot JAR with embedded Tomcat (no external server or `.war` required).
- **Scopes**: `@SessionScope` (`UserSessionBean`: holds serializable `token`, `userId`, `username`); `@RequestScope` for all other backing beans.
- **Page Protection (`<f:viewAction>`)**: Protected views verify `userSession.isLoggedIn()` (and `userSession.isAdmin()` on admin pages) before rendering.
- **4-Step Design Wizard & Edit Mode (`new-project.xhtml`)**: Split-screen layout with steps *Style & Base*, *Size & Orientation*, *Openings*, and *Materials & Planning*, supporting presets, unit conversion, template cloning, live 3D/elevation/cost/planning preview, custom manual openings, and in-place editing (`/new-project.xhtml?edit=<id>`).
- **5-Tab Build Plan (`project-plan.xhtml`)**: Organizes content into *Design & Visuals*, *Materials & Cost*, *Cut List*, *Planning & Engineering*, and *Build Guide & Coach*. Includes an interactive 3D viewer (`shed-3d-viewer.js`), grouped BOM, stock cutting bars, structural C24 screening, and interactive DIY checklist.
- **Non-Blocking Async AI Pipeline**: Long-running AI calls submit to `AiAsyncJobTracker` (4 daemon threads, 10-minute retention, max 200 jobs) through `ProjectAiAsyncController` (`/visual`, `/price-check`, `/coach`, `/jobs/{jobId}`) and `ProjectAiAdvisorAsyncController` (`/design-audit`, `/substitutions`, `/schedule`, `/planning-explainer`). `plan-ai-async.js` (`window.ShedAiAsync`) and `plan-ai-advisors.js` poll `/jobs/{jobId}` and render results into the DOM without blocking the browser. `AiProviderUiSupport` centralizes provider labels and availability logic.
- **Safe SVG & Image Rendering**: SVG diagrams are Base64-encoded by `SvgDataUriHelper` into `data:image/svg+xml;base64,...` `<img>` tags. AI concept renders allow only `image/png`, `image/jpeg`, and `image/webp`.
- **CSV & PDF Exports**:
  - `GET /projects/{projectId}/materials.csv` and `/cut-list.csv` (`ProjectPlanCsvController`, `ProjectPlanCsvExporter`) produce formula-safe UTF-8 CSV attachments.
  - `GET /projects/{projectId}/pdf` (`ProjectPlanPdfController`) renders XHTML + inlined `plan-pdf.css` through OpenHTMLtoPDF with `BatikSVGDrawer` (including structural checks, `data:`-only URI resolver, and skipping WebP images with a note).
- **Why `FacesNotifier`?**: Abstracting `FacesContext` behind `FacesNotifier` (`JsfFacesNotifier`) keeps backing beans unit-testable with Mockito.

## 3. Talking to Backend Services

`RestClientConfig` creates three Spring `RestClient` beans from `ServiceClientProperties`:
- `commonAuthRestClient` (`3s` connect / `5s` read, `COMMON_AUTH_URL`, default `http://localhost:9000`) → primary client used by `AuthServiceClient` against [`common-auth`](https://github.com/richard-parry/auth-service) (`/api/v1/auth/login`, `/register`, `/sso-exchange`).
- `authRestClient` → optional legacy fallback client used only when `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`.
- `plannerRestClient` (`15s` connect timeout, `shed.services.planner-read-timeout-seconds` default **`600s`** read timeout for 4-view LocalAI rendering) → used by:
  - `PlannerServiceClient` (`/api/projects`, `/preview`, `/{id}`, `/{id}/checklist`)
  - `GeminiServiceClient` (`/api/gemini-settings`, `/provider`, `/api/projects/{id}/visual`, `/price-check`)
  - `ProjectCoachClient` (`/api/projects/{id}/coach`)
  - `ProjectAiAdvisorClient` (`/api/projects/{id}/ai/{design-audit|substitutions|schedule|planning-explainer}`)
  - `AdminCatalogClient` (`/api/admin/suppliers`, `/api/admin/materials`)

HTTP and transport errors are converted to `RemoteServiceException`.

## 4. Spring Cloud Contract (Consumer Side) & Integration Tests

- **Unit Tests for `common-auth`**: `AuthServiceClientTest` and `SsoControllerTest`.
- **Consumer Contract Tests (5)**:
  - `PlannerServiceClientContractTest` (`shed-planner-service:+:stubs`)
  - `GeminiServiceClientContractTest` (`shed-planner-service:+:stubs`)
  - `ProjectCoachClientContractTest` (`shed-planner-service:+:stubs`)
  - `ProjectAiAdvisorClientContractTest` (`shed-planner-service:+:stubs`)
  - `AuthServiceClientContractTest` (legacy fallback path: `shed-planner-auth:+:stubs`)
- **Integration Tests (9)**:
  - `JsfSmokeIntegrationTest`, `NewProjectWizardIntegrationTest`, `EditProjectPostbackIntegrationTest`, `ProjectPlanPdfIntegrationTest`, `ProjectPlanPriority3IntegrationTest`, `ProjectVisualPostbackIntegrationTest`, `ProjectPriceCheckPostbackIntegrationTest`, `ProjectCoachPostbackIntegrationTest`, `ProjectAiAdvisorRenderIntegrationTest`.

## 5. Quality Gates & Javadocs

All quality gates are inherited from the root `pom.xml`:
- **Default (`mvn test` / `mvn verify`)**: Spring Cloud Contract, ArchUnit (`Web` → `Client` → `Dto`), and JaCoCo (>= 80% line coverage).
- **Static analysis (`mvn verify -Pstatic-analysis`)**: Spotless (`mvn spotless:apply`), SpotBugs + FindSecBugs (`config/spotbugs-exclude.xml`), PMD (`config/pmd-ruleset.xml`), and PITest (>= 65% mutation threshold; skip with `-Dpitest.skip=true`).
- **OWASP Dependency-Check**: `mvn verify -Powasp`.
- **Javadoc convention**: Every non-trivial Java method (everything beyond simple single-field getters/setters) must have Javadocs explaining both its use and implementation. Verify with:
  ```bash
  mvn -pl shed-planner-jsf javadoc:javadoc -Dshow=private -DfailOnError=true
  ```
  *(On Windows PowerShell, quote `-D...` arguments: `"-Dshow=private" "-DfailOnError=true"`.)*
