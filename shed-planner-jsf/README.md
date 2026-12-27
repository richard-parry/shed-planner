# shed-planner-jsf

Jakarta Faces 4.0 (JSF) web front end for **Shed Planner**, powered by **JoinFaces** on Spring Boot.

## Features

- Sign in (`/login.xhtml`), create a new account (`/register.xhtml`), and exchange SSO codes (`/sso?code=...`) via the external [`common-auth`](https://github.com/richard-parry/auth-service) service
- Root URL (`/`) redirects automatically to `/login.xhtml`
- Clickable **Shed Planner** banner title navigates to the welcome screen (`/projects.xhtml`) showing existing projects for the logged-in user as responsive tiles
- Left-hand **hamburger menu** (visible when signed in) with quick links to **New Project** (`/new-project.xhtml`), **My Projects** (`/projects.xhtml`), **Gemini API Key** (`/gemini-settings.xhtml`), and **H2 Databases** (`/admin-db.xhtml`, shown only for `admin`)
- Per-user **Gemini API Key** page (`/gemini-settings.xhtml`) to store, inspect (masked), or remove your personal Gemini API key used for image generation (with automatic LocalAI fallback status when no key is configured)
- Dedicated **Create New Project** screen (`/new-project.xhtml`) with required name/description plus optional parameters:
  - Width, length, and height (m)
  - **Base Material** (`Poured Concrete`, `Paving Slabs` default, `Plastic Grids`, `Elevated Timber Frame`, `Gravel Base`, `Ground Screws`) with comparison popover and live contextual tooltip
  - **Roof Type** (`Pent Roof`, `Apex Roof`, `Barn (Gambrel)`, `Lean-To`) with comparison popover and live contextual tooltip
  - **Cladding** (`Metal`, `Feather Board`, `Tongue and Groove`, `Log`)
  - **Roofing Material** (`Metal`, `EPDM`, `Felt`, `Felt Shingles`, `Liquid Roof`)
- Click any project tile (**View Plan**) to open the dedicated build plan screen (`/project-plan.xhtml?id=<project-id>`) showing project parameters, **Concept Visualization (Gemini Nano Banana)** renders generated with the logged-in user's API key, total materials required (with estimated costs, suggested suppliers, and total cost), and a stage-by-stage breakdown of instructions, per-stage required materials, and diagrams
- Spring Cloud Contract consumer tests verifying integration against `shed-planner-service` stubs (plus unit tests for `common-auth` integration)

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8080` | HTTP port |
| `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL of the external [`common-auth`](https://github.com/richard-parry/auth-service) service |
| `COMMON_AUTH_ENABLED` | `true` | Use `common-auth` as the primary authentication service |
| `SHED_AUTH_FALLBACK_ENABLED` | `false` | Optional legacy auth fallback toggle |
| `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback auth base URL (only used if `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`) |
| `SHED_PLANNER_BASE_URL` | `http://localhost:8082` | Base URL of `shed-planner-service` |
| `SHED_PLANNER_READ_TIMEOUT_SECONDS` | `300` | Read timeout for calls to `shed-planner-service` (sized for LocalAI concept image generation) |
| `SHED_ADMIN_USERNAME` | `admin` | Username allowed to view **H2 Databases** (`/admin-db.xhtml`) |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS when clearing the H2 cookie on logout |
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

# Run OWASP Dependency-Check
mvn -pl shed-planner-jsf verify -Powasp
```

Open [http://localhost:8080](http://localhost:8080) in your browser.

## Developer Guide

New to Jakarta Faces (JSF), JoinFaces, Facelets `.xhtml`, or Spring scopes? Read [DEV_GUIDE.md](DEV_GUIDE.md).
