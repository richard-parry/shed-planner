# Shed Planner

Multi-module Spring Boot application for creating, storing, and viewing step-by-step plans to build a shed.

## Architecture

```text
+--------------------+         HTTP (REST)         +-----------------------------+
|  shed-planner-jsf  | --------------------------> |   common-auth (external)    |
|    (Port 8080)     |  /api/v1/auth/              |         (Port 9000)         |
|  Jakarta Faces 4.0 |  register/login/sso-exchange| richard-parry/auth-service  |
+--------------------+                             +-----------------------------+
          |                                                       ^
          | HTTP (REST + Bearer JWT)                              |
          v                                                       | POST /api/v1/auth/introspect
+------------------------+                                        |
| shed-planner-service   | ---------------------------------------+
|      (Port 8082)       |
|  H2: data/*-service-db |
+------------------------+
```

| Module | Port | Purpose | Documentation |
| :--- | :--- | :--- | :--- |
| `shed-planner-service` | `8082` | Authenticated shed project planning API | [README](shed-planner-service/README.md) · [DEV_GUIDE](shed-planner-service/DEV_GUIDE.md) · [DETAILED_DEV_GUIDE](shed-planner-service/DETAILED_DEV_GUIDE.md) |
| `shed-planner-jsf` | `8080` | Jakarta Faces 4.0 (JoinFaces) web front end | [README](shed-planner-jsf/README.md) · [DEV_GUIDE](shed-planner-jsf/DEV_GUIDE.md) · [DETAILED_DEV_GUIDE](shed-planner-jsf/DETAILED_DEV_GUIDE.md) |

Authentication is provided externally by [`common-auth`](https://github.com/richard-parry/auth-service) (default port `9000`).

## Prerequisites

- **Java 21** (OpenJDK or equivalent)
- **Apache Maven 3.9+**
- **`common-auth`** from [`https://github.com/richard-parry/auth-service`](https://github.com/richard-parry/auth-service) running on port `9000` (configurable via `COMMON_AUTH_URL`)

## Build & Verify Everything

From the repository root:

```bash
# Default build: compiles, runs unit/contract/ArchUnit tests, and JaCoCo coverage check
mvn clean install

# Include static analysis and mutation testing (Spotless, SpotBugs + FindSecBugs, PMD, PITest)
mvn clean install -Pstatic-analysis
```

Build order is managed automatically by Maven:
1. `shed-planner-service` (verifies its producer contracts and installs its `-stubs.jar`)
2. `shed-planner-jsf` (runs consumer contract tests against `shed-planner-service` stubs)

### Quality & Contract Gates

Every module inherits these checks from the root `pom.xml`:

| Tool | Purpose | Run Command |
| :--- | :--- | :--- |
| **Spring Cloud Contract** | Validates HTTP API contracts between services via MockMvc + WireMock stubs | `mvn test` |
| **Spotless** | Enforces Google Java Format (`src/main/java` & `src/test/java`) | `mvn verify -Pstatic-analysis` / `mvn spotless:apply` |
| **SpotBugs + FindSecBugs** | Bytecode bug & security vulnerability analysis | `mvn verify -Pstatic-analysis` / `mvn spotbugs:check` |
| **PMD** | Java style, design, and code-smell analysis (`config/pmd-ruleset.xml`) | `mvn verify -Pstatic-analysis` / `mvn pmd:check` |
| **ArchUnit** | Enforces package layering, Spring naming, and coding rules | `mvn test` |
| **JaCoCo** | Enforces >= 80% line coverage (ignores Lombok `@Generated` code) | `mvn verify` |
| **PITest** | Mutation testing against unit tests (`>= 65%` mutation threshold) | `mvn verify -Pstatic-analysis` (skip with `-Dpitest.skip=true`) |
| **OWASP Dependency-Check** | Scans dependencies for known CVEs (CVSS >= 7 fails build) | `mvn verify -Powasp` (set `NVD_API_KEY` env var) |

## Running Locally

### 1. Start `common-auth`

Clone and run the external [`common-auth`](https://github.com/richard-parry/auth-service) service (runs on `http://localhost:9000` by default and can also be run via its `Dockerfile`):

```bash
git clone https://github.com/richard-parry/auth-service.git
cd auth-service
mvn spring-boot:run
```

### 2. Start the Shed Planner Services

Start each module in its own terminal from the `shed-planner` repository root (both connect to `common-auth` at `COMMON_AUTH_URL`, default `http://localhost:9000`):

```bash
mvn -pl shed-planner-service spring-boot:run
mvn -pl shed-planner-jsf spring-boot:run
```

### 3. Open the App

Then open [http://localhost:8080](http://localhost:8080) in your browser.

### Photorealistic Shed Visualizer (Gemini Nano Banana / LocalAI Fallback)

Each signed-in user can configure their own personal Gemini API key from **Menu → Gemini API Key** (`/gemini-settings.xhtml`). Keys are encrypted at rest in `shed-planner-service` using AES-256-GCM (override `SHED_GEMINI_ENCRYPTION_SECRET` in production) and are never returned in full or shared between users. Once saved, open any build plan (`/project-plan.xhtml?id=<project-id>`) to generate a photorealistic concept render of the shed via `gemini-nano-banana-2.1`.

If a user has **not** saved a Gemini API key and `SHED_LOCALAI_ENABLED=true` (the default), `shed-planner-service` automatically falls back to a Dockerized **LocalAI** OpenAI-compatible image endpoint (`/v1/images/generations`) using `flux.1-dev-ggml` (configurable via `SHED_LOCALAI_MODEL` and `SHED_LOCALAI_BASE_URL`).

### Live UK Material Price Check (Gemini Helium + Google Search Grounding)

Users with a saved Gemini API key can run a **Live UK Material Price Check** on any build plan (`/project-plan.xhtml?id=<project-id>`). It calls `gemini-helium` (configurable via `SHED_GEMINI_TEXT_MODEL`) through the Gemini Interactions API (`POST /v1beta/interactions`) with `google_search` grounding and structured JSON output to compare each plan material's static estimate against current UK retail prices in GBP (inc. VAT), complete with supplier links, source citations, and the Google Search queries executed. Results are persisted per project in `project_price_checks`.

### AI Shed Build Coach (Gemini Helium + Stateful Interactions API)

Users with a saved Gemini API key can also ask follow-up questions in the **AI Shed Build Coach** card on any build plan (`/project-plan.xhtml?id=<project-id>`). It exposes `GET`, `POST`, and `DELETE /api/projects/{id}/coach` and calls `gemini-helium` via `POST /v1beta/interactions` with `store: true` and `previous_interaction_id` chaining for server-side multi-turn state. Each turn re-sends the interaction-scoped `system_instruction` grounded on the project's exact dimensions, parameters, materials, and build stages, persists the transcript and latest interaction ID per project in `project_coach_sessions`, and automatically recovers with recent history if an upstream interaction ID expires.

## Running with Docker (LocalAI Fallback)

`docker-compose.localai.yml` starts only the LocalAI fallback container on host port `8085` (avoiding clashes with `shed-planner-jsf` on `8080`, `shed-planner-service` on `8082`, and `common-auth` on `9000`), supporting both **NVIDIA GPU** (`--profile gpu`) and **CPU** (`--profile cpu`) profiles:

```bash
# GPU (recommended)
docker compose -f docker-compose.localai.yml --profile gpu up -d

# CPU fallback (slower, no GPU required)
docker compose -f docker-compose.localai.yml --profile cpu up -d
```

Then start `common-auth` (from [`https://github.com/richard-parry/auth-service`](https://github.com/richard-parry/auth-service)), `shed-planner-service`, and `shed-planner-jsf` locally as shown above, and open [http://localhost:8080](http://localhost:8080).

Model weights are downloaded into `./localai-data/` on first launch. The `data/` and `localai-data/` directories are created automatically and excluded from Git via `.gitignore`.

## Admin H2 Database Console Access

To inspect the `shed-planner-service` H2 database from the browser:
1. `common-auth` bootstraps an `admin` account by default (configurable via `COMMON_ADMIN_USERNAME` / `COMMON_ADMIN_PASSWORD` in `auth-service`, matching `SHED_ADMIN_USERNAME`, default `admin`), or register/sign in with the configured admin username at http://localhost:8080/login.xhtml.
2. Sign in as `admin`, open the left-hand hamburger menu, and choose **H2 Databases**.
3. Click **Open Service H2 Console** (`8082`) to access `shed-planner-service`'s H2 database (`jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE`).

The service H2 console validates the signed JWT via `common-auth` on every `/h2-console/**` request, returns `401` when unauthenticated or `403` for non-admin users, and revokes the `SHED_H2_TOKEN` cookie on logout. `common-auth` manages its own database independently in the [`auth-service`](https://github.com/richard-parry/auth-service) repository (with its H2 console disabled by default via `COMMON_AUTH_H2_CONSOLE=false`).

- **Local runs:** `spring.h2.console.settings.web-allow-others` (`SHED_H2_WEB_ALLOW_OTHERS`) defaults to `false` (loopback only), and `SHED_DATA_DIR` defaults to `./data` (`jdbc:h2:file:./data/shed-planner-service-db;AUTO_SERVER=TRUE`).
