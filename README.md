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
| `shed-planner-auth` | `8081` | User registration, login, and JWT validation | [README](shed-planner-auth/README.md) · [DEV_GUIDE](shed-planner-auth/DEV_GUIDE.md) |
| `shed-planner-service` | `8082` | Authenticated shed project planning API | [README](shed-planner-service/README.md) · [DEV_GUIDE](shed-planner-service/DEV_GUIDE.md) |
| `shed-planner-jsf` | `8080` | Jakarta Faces 4.0 (JoinFaces) web front end | [README](shed-planner-jsf/README.md) · [DEV_GUIDE](shed-planner-jsf/DEV_GUIDE.md) |

## Prerequisites

- **Java 21** (OpenJDK or equivalent)
- **Apache Maven 3.9+**

## Build & Verify Everything

From the repository root:

```bash
mvn clean install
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
| **Spotless** | Enforces Google Java Format (`src/main/java` & `src/test/java`) | `mvn spotless:check` / `mvn spotless:apply` |
| **SpotBugs + FindSecBugs** | Bytecode bug & security vulnerability analysis | `mvn spotbugs:check` |
| **PMD** | Java style, design, and code-smell analysis (`config/pmd-ruleset.xml`) | `mvn pmd:check` |
| **ArchUnit** | Enforces package layering, Spring naming, and coding rules | `mvn test` |
| **JaCoCo** | Enforces >= 80% line coverage (ignores Lombok `@Generated` code) | `mvn verify` |
| **PITest** | Mutation testing against unit tests (`>= 65%` mutation threshold) | `mvn verify` (skip with `-Dpitest.skip=true`) |
| **OWASP Dependency-Check** | Scans dependencies for known CVEs (CVSS >= 7 fails build) | `mvn verify -Powasp` (set `NVD_API_KEY` env var) |

## Running All 3 Services Locally

### Using the Start Script (Recommended)

The start scripts launch all three services in dependency order (`shed-planner-auth` → `shed-planner-service` → `shed-planner-jsf`), wait for each `/actuator/health` endpoint to report `UP`, write logs to `logs/`, and stop all three cleanly when you press `Ctrl+C`.

**Windows (PowerShell):**
```powershell
.\start-all.ps1

# Optional: rebuild packaged JARs before starting
.\start-all.ps1 -Build
```

**Linux / macOS / Git Bash:**
```bash
./start-all.sh

# Optional: rebuild packaged JARs before starting
./start-all.sh --build
```

### Manually in Separate Terminals

Start each service in its own terminal from the repository root (so both backend services share `./data/` with separate H2 database files):

```bash
mvn -pl shed-planner-auth spring-boot:run
mvn -pl shed-planner-service spring-boot:run
mvn -pl shed-planner-jsf spring-boot:run
```

Then open [http://localhost:8080](http://localhost:8080) in your browser.

### Photorealistic Shed Visualizer (Gemini Nano Banana)

Each signed-in user can configure their own personal Gemini API key from **Menu → Gemini API Key** (`/gemini-settings.xhtml`). Keys are encrypted at rest in `shed-planner-service` using AES-256-GCM (override `SHED_GEMINI_ENCRYPTION_SECRET` in production) and are never returned in full or shared between users. Once saved, open any build plan (`/project-plan.xhtml?id=<project-id>`) to generate a photorealistic concept render of the shed via `gemini-nano-banana-2.1`.

The `data/` and `logs/` directories are created automatically and excluded from Git via `.gitignore`.

## Admin H2 Database Console Access

To inspect either H2 database from the browser:
1. Register the `admin` user once from http://localhost:8080/register.xhtml (configurable via `SHED_ADMIN_USERNAME`, default `admin`).
2. Sign in as `admin`, open the left-hand hamburger menu, and choose **H2 Databases**.
3. Click **Open Auth H2 Console** (`8081`) or **Open Service H2 Console** (`8082`).

Both consoles remain bound to localhost (`web-allow-others: false`), validate the signed JWT on every `/h2-console/**` request, return `401` when unauthenticated or `403` for non-admin users, and revoke the browser cookie on logout.
