# Developer Guide: `shed-planner-jsf`

This guide gives a high-level overview of `shed-planner-jsf` (port `8080`), the Jakarta Faces 4.0 (JoinFaces) web front end for **Shed Planner**. For a class-by-class walkthrough of every page, backing bean, client, and PDF rendering pipeline, see [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md).

## 1. How the Module Is Organized

```text
src/main/java/com/shedplanner/jsf/
  JsfApplication.java
  config/   ServiceClientProperties, H2ConsoleProperties, JsfLookupProperties,
            RestClientConfig, ViewRedirectController, YamlLookupLoader
  dto/      26 immutable Java record DTOs matching backend REST APIs
  client/   AuthServiceClient, PlannerServiceClient, GeminiServiceClient,
            AdminCatalogClient, RemoteServiceException
  web/      Session & auth (UserSessionBean, AuthBean, SsoController, FacesNotifier, JsfFacesNotifier)
            Options & creation (FormOptionsStartupLoader, FormOptionsData, ShedFormOptions,
              ShedOptionInfo, OpeningsAndRoofForm, CreateProjectBean, ProjectTemplateBean)
            Projects & plan (ProjectsBean, ProjectPlanBean, PlanInstructionParser,
              SvgDataUriHelper, ProjectChecklistBean)
            Visuals & Gemini (ProjectVisualBean, VisualGallerySupport, GeminiSettingsBean)
            PDF export (ProjectPlanPdfController, ProjectPlanPdfRenderer,
              ProjectPlanPdfHtmlBuilder, PdfHtmlSupport, PdfVisualCollector,
              PdfVisualAndPlanningRenderer, PdfPlanningSectionRenderer,
              PdfStagesSectionRenderer, PdfGenerationException)
            Admin (AdminCatalogBean, AdminMaterialBean, AdminDbBean)

src/main/resources/
  application.yml
  lookups/shed-form-options.yml    Externalized form dropdowns, tooltips & defaults
  pdf/plan-pdf.css                 A4 print stylesheet for OpenHTMLtoPDF
  META-INF/resources/
    templates/layout.xhtml         Shared page shell (hamburger menu, header, logout, messages)
    resources/css/styles.css       Responsive UI & browser print styles
    login.xhtml                    Sign-in page
    register.xhtml                 Registration page
    projects.xhtml                 Project cards dashboard with SVG elevations
    new-project.xhtml              Create-project wizard with tooltips, template cloning & UK planning
    project-plan.xhtml             Full plan view (elevations, planning, visuals, BOM, cut list, checklist, stages)
    gemini-settings.xhtml          Per-user Gemini API key settings & LocalAI fallback status
    admin-suppliers.xhtml          Admin-only suppliers & materials catalog CRUD
    admin-db.xhtml                 Admin-only H2 database console launcher
```

## 2. Jakarta Faces (JSF) & JoinFaces Basics

- **JoinFaces**: Runs Jakarta Faces 4.0 inside a standard Spring Boot JAR with embedded Tomcat (no external application server or `.war` required).
- **Facelets (`.xhtml`) & EL (`#{...}`)**: Pages compose `/templates/layout.xhtml` via `<ui:composition>` and bind inputs/actions directly to Spring beans.
- **Scopes**:
  - `@SessionScope` (`UserSessionBean`): Holds only serializable strings (`token`, `userId`, `username`).
  - `@RequestScope` (all other backing beans): Created fresh per HTTP request.
- **Page Protection (`<f:viewAction>`)**: Protected views verify `userSession.isLoggedIn()` (and `userSession.isAdmin()` on admin pages) before rendering, redirecting unauthenticated users to `/login.xhtml` and non-admins to `/projects.xhtml`.
- **Ajax & Postback Resilience**: Interactive sections (`new-project.xhtml` flat-roof slope preview, template cloning, UK planning toggle; `project-plan.xhtml` DIY checklist) use `<f:ajax>`. Because JSF posts back to `/project-plan.xhtml` without `?id=...`, `visualForm` and `checklistForm` preserve `projectId` in hidden inputs and keep postback-critical sections rendered when `facesContext.postback` is true.
- **Safe SVG & Image Rendering**: SVG diagrams are Base64-encoded by `SvgDataUriHelper` into `data:image/svg+xml;base64,...` `<img>` tags so embedded markup cannot execute scripts in the browser; non-SVG diagram references remain escaped text (`escape="true"`). AI concept renders are restricted to `image/png`, `image/jpeg`, and `image/webp` by `VisualGallerySupport`.
- **Why `FacesNotifier`?**: Abstracting `FacesContext` behind `FacesNotifier` (`JsfFacesNotifier` in production) keeps backing beans unit-testable with Mockito without static mocking.
- **Externalized Form Options**: `FormOptionsStartupLoader` loads `shed-form-options.yml` (overridable via `SHED_LOOKUP_FORM_OPTIONS`) into `ShedFormOptions` at startup.
- **PDF Export**: `GET /projects/{projectId}/pdf` (`ProjectPlanPdfController`) renders XHTML + inlined `plan-pdf.css` through OpenHTMLtoPDF with `BatikSVGDrawer`. A custom URI resolver (`resolveDataUriOnly`) permits only `data:` URIs to block SSRF/file reads, and `PdfVisualCollector` skips WebP images (unsupported by PDFBox) with an explanatory note.
- **H2 Console URL Overrides**: `H2ConsoleProperties` (`shed.h2.*`) separates internal service-to-service URLs (`shed.services.*`) from browser-facing H2 console links (`SHED_H2_PLANNER_BASE_URL`) and lets `SHED_DATA_DIR` (`./data` by default) be overridden when proxied or containerized.

## 3. Talking to Backend Services

`RestClientConfig` creates three Spring `RestClient` beans from `ServiceClientProperties`:
- `commonAuthRestClient` (`3s` connect timeout, `5s` read timeout, pointing to `COMMON_AUTH_URL`, default `http://localhost:9000`) → primary client used by `AuthServiceClient` against the external [`common-auth`](https://github.com/richard-parry/auth-service) service (`/api/v1/auth/login`, `/api/v1/auth/register`, and `/api/v1/auth/sso-exchange` via `SsoController`).
- `authRestClient` → optional legacy fallback client used only when `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`.
- `plannerRestClient` (`15s` connect timeout, `shed.services.planner-read-timeout-seconds` default `300s` read timeout for AI image generation) → used by:
  - `PlannerServiceClient` (`/api/projects`, `/api/projects/{id}`, `/api/projects/{id}/checklist`)
  - `GeminiServiceClient` (`/api/gemini-settings`, `/api/projects/{id}/visual`)
  - `AdminCatalogClient` (`/api/admin/suppliers`, `/api/admin/materials`)

HTTP and transport errors are converted to `RemoteServiceException` and displayed cleanly via `<h:messages>`.

## 4. Spring Cloud Contract (Consumer Side) & Tests

`PlannerServiceClient` and `GeminiServiceClient` are verified against published WireMock stubs from `~/.m2`, while unit tests cover `common-auth` integration:
- `AuthServiceClientTest` & `SsoControllerTest`: Verify `common-auth` login, register, SSO exchange, and fallback behavior.
- `PlannerServiceClientContractTest` (`com.shedplanner:shed-planner-service:+:stubs` — projects, checklist, and admin catalog)
- `GeminiServiceClientContractTest` (`com.shedplanner:shed-planner-service:+:stubs` — Gemini settings and project visuals)
- `AuthServiceClientContractTest`: Retained to exercise the legacy fallback client path (`com.shedplanner:shed-planner-auth:+:stubs`).

Integration tests boot the real JoinFaces + Spring Boot server:
- `JsfSmokeIntegrationTest`: Verifies `/login.xhtml` and `/register.xhtml` render HTTP 200.
- `ProjectPlanPdfIntegrationTest`: Verifies end-to-end PDF byte generation.
- `ProjectVisualPostbackIntegrationTest`: Verifies JSF postback behavior on `project-plan.xhtml`.

## 5. Quality Gates

All 8 checks are inherited from the root `pom.xml`: Spring Cloud Contract, ArchUnit (`Web` → `Client` → `Dto`), and JaCoCo (>= 80% line coverage) run by default; Spotless (`mvn spotless:apply`), SpotBugs + FindSecBugs, PMD (`config/pmd-ruleset.xml`), and PITest (>= 65% mutation threshold; skip with `-Dpitest.skip=true`) run only with `-Pstatic-analysis`; OWASP Dependency-Check runs with `-Powasp`.
