# Shed Planner

Multi-module Spring Boot application for creating, storing, and viewing step-by-step plans to build a shed.

## Architecture

```text
+--------------------+         HTTP (REST)         +------------------------+
|  shed-planner-jsf  | --------------------------> |   shed-planner-auth    |
|    (Port 8080)     |    register / login         |      (Port 8081)       |
|  Jakarta Faces 4.0 |                             |   H2: data/*-auth-db   |
+--------------------+                             +------------------------+
          |                                                    ^
          | HTTP (REST + Bearer JWT)                           |
          v                                                    | GET /api/auth/validate
+------------------------+                                     |
| shed-planner-service   | ------------------------------------+
|      (Port 8082)       |
|  H2: data/*-service-db |
+------------------------+
```

| Module | Port | Purpose | Documentation |
| :--- | :--- | :--- | :--- |
| `shed-planner-auth` | `8081` | User registration, login, and JWT validation | [README](shed-planner-auth/README.md) · [DEV_GUIDE](shed-planner-auth/DEV_GUIDE.md) · [DETAILED_DEV_GUIDE](shed-planner-auth/DETAILED_DEV_GUIDE.md) |
| `shed-planner-service` | `8082` | Authenticated shed project planning API | [README](shed-planner-service/README.md) · [DEV_GUIDE](shed-planner-service/DEV_GUIDE.md) · [DETAILED_DEV_GUIDE](shed-planner-service/DETAILED_DEV_GUIDE.md) |
| `shed-planner-jsf` | `8080` | Jakarta Faces 4.0 (JoinFaces) web front end | [README](shed-planner-jsf/README.md) · [DEV_GUIDE](shed-planner-jsf/DEV_GUIDE.md) · [DETAILED_DEV_GUIDE](shed-planner-jsf/DETAILED_DEV_GUIDE.md) |

## Prerequisites

- **Java 21** (OpenJDK or equivalent)
- **Apache Maven 3.9+**

## Build & Verify Everything

From the repository root:

```bash
# Default build: compiles, runs unit/contract/ArchUnit tests, and JaCoCo coverage check
mvn clean install

# Include static analysis and mutation testing (Spotless, SpotBugs + FindSecBugs, PMD, PITest)
mvn clean install -Pstatic-analysis
```

Build order is managed automatically by Maven:
1. `shed-planner-auth` (verifies producer contracts and installs its `-stubs.jar`)
2. `shed-planner-service` (runs consumer contract tests against auth stubs, verifies its own producer contracts, and installs its `-stubs.jar`)
3. `shed-planner-jsf` (runs consumer contract tests against both auth and service stubs)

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

## Running All 3 Services Locally

### Using the Start Script (Recommended)

The start scripts display an interactive menu so you can choose how to run Shed Planner:
1. Start Shed services locally - no Docker or LocalAI
2. Start Shed services locally - with Docker LocalAI (prompts for `cpu` or `gpu` profile)
3. Start Shed services in Docker - no LocalAI
4. Start Shed services in Docker - with LocalAI (prompts for `cpu` or `gpu` profile)
5. Exit and do nothing

When running locally (options 1 & 2), the scripts launch all three services in dependency order (`shed-planner-auth` → `shed-planner-service` → `shed-planner-jsf`), wait for each `/actuator/health` endpoint to report `UP`, write logs to `logs/`, and stop cleanly when you press `Ctrl+C` (also stopping the Docker LocalAI container for option 2).

**Windows (PowerShell):**
```powershell
.\start-all.ps1

# Optional: rebuild packaged JARs before starting local services
.\start-all.ps1 -Build

# Optional: skip interactive prompts
.\start-all.ps1 -Option 2 -Profile cpu
```

**Linux / macOS / Git Bash:**
```bash
./start-all.sh

# Optional: rebuild packaged JARs before starting local services
./start-all.sh --build

# Optional: skip interactive prompts
./start-all.sh --option 4 --profile cpu
```

### Manually in Separate Terminals

Start each service in its own terminal from the repository root (so both backend services share `./data/` with separate H2 database files):

```bash
mvn -pl shed-planner-auth spring-boot:run
mvn -pl shed-planner-service spring-boot:run
mvn -pl shed-planner-jsf spring-boot:run
```

Then open [http://localhost:8080](http://localhost:8080) in your browser.

### Photorealistic Shed Visualizer (Gemini Nano Banana / LocalAI Fallback)

Each signed-in user can configure their own personal Gemini API key from **Menu → Gemini API Key** (`/gemini-settings.xhtml`). Keys are encrypted at rest in `shed-planner-service` using AES-256-GCM (override `SHED_GEMINI_ENCRYPTION_SECRET` in production) and are never returned in full or shared between users. Once saved, open any build plan (`/project-plan.xhtml?id=<project-id>`) to generate a photorealistic concept render of the shed via `gemini-nano-banana-2.1`.

If a user has **not** saved a Gemini API key and `SHED_LOCALAI_ENABLED=true` (the default), `shed-planner-service` automatically falls back to a Dockerized **LocalAI** OpenAI-compatible image endpoint (`/v1/images/generations`) using `flux.1-dev-ggml` (configurable via `SHED_LOCALAI_MODEL` and `SHED_LOCALAI_BASE_URL`).

### Live UK Material Price Check (Gemini Helium + Google Search Grounding)

Users with a saved Gemini API key can run a **Live UK Material Price Check** on any build plan (`/project-plan.xhtml?id=<project-id>`). It calls `gemini-helium` (configurable via `SHED_GEMINI_TEXT_MODEL`) through the Gemini Interactions API (`POST /v1beta/interactions`) with `google_search` grounding and structured JSON output to compare each plan material's static estimate against current UK retail prices in GBP (inc. VAT), complete with supplier links, source citations, and the Google Search queries executed. Results are persisted per project in `project_price_checks`.

### AI Shed Build Coach (Gemini Helium + Stateful Interactions API)

Users with a saved Gemini API key can also ask follow-up questions in the **AI Shed Build Coach** card on any build plan (`/project-plan.xhtml?id=<project-id>`). It exposes `GET`, `POST`, and `DELETE /api/projects/{id}/coach` and calls `gemini-helium` via `POST /v1beta/interactions` with `store: true` and `previous_interaction_id` chaining for server-side multi-turn state. Each turn re-sends the interaction-scoped `system_instruction` grounded on the project's exact dimensions, parameters, materials, and build stages, persists the transcript and latest interaction ID per project in `project_coach_sessions`, and automatically recovers with recent history if an upstream interaction ID expires.

## Running with Docker (LocalAI Fallback)

Two Docker Compose options are provided, each supporting both **NVIDIA GPU** (`--profile gpu`) and **CPU** (`--profile cpu`) profiles:

### Option 1: LocalAI Container Only (Apps Run Locally on Host)

Starts only LocalAI on host port `8085` (avoiding clashes with `shed-planner-jsf` on `8080`, `shed-planner-auth` on `8081`, and `shed-planner-service` on `8082`).

```bash
# GPU (recommended)
docker compose -f docker-compose.localai.yml --profile gpu up -d

# CPU fallback (slower, no GPU required)
docker compose -f docker-compose.localai.yml --profile cpu up -d
```

Then start the 3 Spring Boot services locally with `.\start-all.ps1` (Windows) or `./start-all.sh` (Linux/macOS) and open [http://localhost:8080](http://localhost:8080).

### Option 2: Full Containerized Stack (All 3 Apps + LocalAI)

Builds and runs `shed-planner-auth`, `shed-planner-service`, `shed-planner-jsf`, and LocalAI together on the shared `ai-network`. `shed-planner-jsf` exposes port `8080` (override with `JSF_PORT`), while `shed-planner-service` connects to LocalAI internally at `http://localai:8080`. LocalAI is also mapped to host port `8085` (override with `LOCALAI_PORT`) for inspection.

```bash
# GPU (recommended)
docker compose --profile gpu up --build

# CPU fallback (slower, no GPU required)
docker compose --profile cpu up --build
```

Open [http://localhost:8080](http://localhost:8080) in your browser. The web apps start immediately even while LocalAI is still downloading model weights on first launch into `./localai-data/` (excluded from Git via `.gitignore`).

The `data/`, `logs/`, and `localai-data/` directories are created automatically and excluded from Git via `.gitignore`.

## Admin H2 Database Console Access

To inspect either H2 database from the browser:
1. Register the `admin` user once from http://localhost:8080/register.xhtml (configurable via `SHED_ADMIN_USERNAME`, default `admin`).
2. Sign in as `admin`, open the left-hand hamburger menu, and choose **H2 Databases**.
3. Click **Open Auth H2 Console** (`8081`) or **Open Service H2 Console** (`8082`).

Both consoles validate the signed JWT on every `/h2-console/**` request, return `401` when unauthenticated or `403` for non-admin users, and revoke the `SHED_H2_TOKEN` cookie on logout.

- **Local runs:** `spring.h2.console.settings.web-allow-others` defaults to `false` (loopback only), and JDBC URLs resolve under `./data/` (`jdbc:h2:file:./data/shed-planner-*-db;AUTO_SERVER=TRUE`).
- **Docker runs:** `docker-compose.yml` publishes both backend ports bound to host loopback (`127.0.0.1:8081` and `127.0.0.1:8082`, overridable via `AUTH_PORT` and `SERVICE_PORT`), sets `SHED_H2_WEB_ALLOW_OTHERS=true` so Docker bridge traffic reaches H2's `WebServlet`, and configures `SHED_H2_AUTH_BASE_URL` / `SHED_H2_PLANNER_BASE_URL` so the browser form targets `http://localhost:8081` and `http://localhost:8082` instead of internal container hostnames. Because the H2 console executes inside each backend container, the displayed JDBC URL uses `SHED_DATA_DIR=/app/data` (the mounted Docker volume path inside the container).
