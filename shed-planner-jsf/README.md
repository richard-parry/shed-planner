# shed-planner-jsf

Jakarta Faces 4.0 (JSF) web front end for **Shed Planner**, powered by **JoinFaces** on Spring Boot.

## Features

- Sign in (`/login.xhtml`), create a new account (`/register.xhtml`), and exchange SSO codes (`/sso?code=...`) via the external [`common-auth`](https://github.com/richard-parry/auth-service) service
- Root URL (`/`) redirects automatically to `/login.xhtml`
- Clickable **Shed Planner** banner title navigates to the dashboard (`/projects.xhtml`) showing saved projects as responsive tiles with front/side elevation previews, edit links, and side-by-side project comparison
- Left-hand **hamburger menu** (visible when signed in) with quick links to **New Project** (`/new-project.xhtml`), **My Projects** (`/projects.xhtml`), **AI & Gemini Settings** (`/gemini-settings.xhtml`), plus admin-only **Suppliers & Materials** (`/admin-suppliers.xhtml`) and **H2 Databases** (`/admin-db.xhtml`)
- Per-user **AI & Gemini Settings** page (`/gemini-settings.xhtml`) to store, inspect (masked), or remove your personal Gemini API key, select your **AI Provider Preference** (`AUTO`, `LOCALAI`, or `GEMINI`), and view LocalAI image (`flux.1-dev-ggml`) and text (`gemma-3-4b-it`) model status
- 4-step split-screen **Design Wizard** (`/new-project.xhtml`) covering *Style & Base*, *Size & Orientation*, *Openings*, and *Materials & Planning*, with:
  - Presets, metric/imperial unit toggle, template cloning from existing projects, and contextual tooltips
  - Live interactive 3D preview (`shed-3d-viewer.js`), front/side/floor SVGs, cost breakdown, UK planning status, and opening validation
  - Custom manual doors and windows, insulation/lining options, and exterior finish colours
  - **Edit Mode** (`/new-project.xhtml?edit=<id>`) to update existing projects in place
- 5-tab **Build Plan** screen (`/project-plan.xhtml?id=<project-id>`):
  - **Design & Visuals**: interactive 3D viewer, elevations, multi-angle 4-view AI Concept Visualizer (Gemini or LocalAI), and **AI Design & Cost-Optimization Audit**
  - **Materials & Cost**: grouped BOM with totals, **Live UK Material Price Check** (Gemini + Google Search grounding in GBP inc. VAT), and **Catalog-Grounded Material Substitution Advisor**
  - **Cut List**: cut schedules and visual timber stock cutting bars
  - **Planning & Engineering**: UK GPDO Class E assessment, structural C24 screening, and **Plain-English Planning & Structural Explainer** (with copyable Neighbour Courtesy Note)
  - **Build Guide & Coach**: interactive DIY checklist, 5-stage instructions with escaped SVG diagrams (including pitch-aware Birdsmouth Notch & Eaves Seat detail), **AI Shed Build Coach**, and **Personalized Weekend Build Schedule**
- Non-blocking async AI execution via polling endpoints under `/projects/{projectId}/ai/*` (`AiAsyncJobTracker`, `plan-ai-async.js`, `plan-ai-advisors.js`)
- Export downloads: A4 PDF build plan (`/projects/{projectId}/pdf`), formula-safe materials CSV (`/projects/{projectId}/materials.csv`), and cut-list CSV (`/projects/{projectId}/cut-list.csv`)
- Spring Cloud Contract consumer tests verifying integration against `shed-planner-service` stubs (plus unit tests for `common-auth` and JoinFaces integration tests)

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8080` | HTTP port |
| `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL of the external [`common-auth`](https://github.com/richard-parry/auth-service) service |
| `COMMON_AUTH_ENABLED` | `true` | Use `common-auth` as the primary authentication service |
| `SHED_AUTH_FALLBACK_ENABLED` | `false` | Optional legacy auth fallback toggle |
| `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback auth base URL (only used if `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`) |
| `SHED_PLANNER_BASE_URL` | `http://localhost:8082` | Base URL of `shed-planner-service` |
| `SHED_PLANNER_READ_TIMEOUT_SECONDS` | `600` | Read timeout for calls to `shed-planner-service` (sized for 4-view LocalAI concept image generation) |
| `SHED_LOOKUP_FORM_OPTIONS` | `classpath:lookups/shed-form-options.yml` | Externalized form options & tooltip catalog |
| `SHED_ADMIN_USERNAME` | `admin` | Username allowed to view **Suppliers & Materials** and **H2 Databases** |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS when clearing the H2 cookie on logout |
| `SHED_H2_PLANNER_BASE_URL` | `${shed.services.planner-base-url}` | Browser-facing Planner H2 console base URL override |
| `SHED_DATA_DIR` | `./data` | Data directory displayed in H2 JDBC URLs |
| `joinfaces.faces.project-stage` | `Development` | Jakarta Faces runtime stage |

## Build, Test & Run

Install `shed-planner-service` first so its contract stubs are available in `~/.m2`:

```bash
mvn -pl shed-planner-service install
```

Then build, test, or run `shed-planner-jsf`:

```bash
# Build, run tests, contract tests, and JaCoCo coverage check
mvn -pl shed-planner-jsf clean install

# Run static analysis and mutation testing (Spotless, SpotBugs, PMD, PITest)
mvn -pl shed-planner-jsf verify -Pstatic-analysis

# Run locally (start external common-auth from https://github.com/richard-parry/auth-service and shed-planner-service first)
mvn -pl shed-planner-jsf spring-boot:run

# Auto-format Java source files
mvn -pl shed-planner-jsf spotless:apply

# Run static analysis without PITest during quick iteration
mvn -pl shed-planner-jsf verify -Pstatic-analysis -Dpitest.skip=true

# Verify Javadoc completeness and HTML/doclint (quote -D flags in PowerShell)
mvn -pl shed-planner-jsf javadoc:javadoc -Dshow=private -DfailOnError=true

# Run OWASP Dependency-Check
mvn -pl shed-planner-jsf verify -Powasp
```

Open [http://localhost:8080](http://localhost:8080) in your browser.

## Developer Guides

- Overview of Jakarta Faces, scopes, async AI, clients, and quality gates: [DEV_GUIDE.md](DEV_GUIDE.md)
- Complete class-by-class catalog, `.xhtml`/JS inventory, and walkthroughs: [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md)
