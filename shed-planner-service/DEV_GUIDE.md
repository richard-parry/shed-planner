# Developer Guide: `shed-planner-service`

This guide walks through how `shed-planner-service` works for developers who are new to Spring Boot, Spring Security filters, relational JPA modeling, `RestClient`, and Spring Cloud Contract.

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/service`:

```text
controller/   REST endpoints (ProjectController) and error handler (GlobalExceptionHandler)
service/      ProjectService, ProjectMapper, BasePlanGenerator, ProjectNotFoundException
security/     AuthTokenFilter, AuthClient, AuthenticatedUser
repository/   ShedProjectRepository (Spring Data JPA)
domain/       Relational JPA entities (ShedProject, ProjectParameter, MaterialItem, BuildStage, StageDiagram)
dto/          Immutable Java record DTOs for API requests and responses
config/       SecurityConfig, RestClientConfig, AuthServiceProperties
```

## 2. How Authentication Works on Every Request

1. A client calls `GET /api/projects` with `Authorization: Bearer <jwt>`.
2. **`AuthTokenFilter`** (extending Spring's `OncePerRequestFilter`) intercepts the request before it reaches any controller.
3. It extracts the token and passes it to **`AuthClient`**, which uses Spring's modern **`RestClient`** to call `GET /api/auth/validate` on `shed-planner-auth`.
4. If the token is valid, `AuthTokenFilter` stores an **`AuthenticatedUser(userId, username)`** inside Spring's `SecurityContextHolder`.
5. If the header is missing or invalid, `SecurityConfig`'s custom `AuthenticationEntryPoint` immediately returns `401 Unauthorized` as JSON — the controller never runs.
6. Controllers receive the current user via `@AuthenticationPrincipal AuthenticatedUser user` and pass `user.userId()` into `ProjectService` so every database query enforces owner isolation.

## 3. Relational Data Model (JPA + H2)

A `ShedProject` owns three child collections using `@OneToMany(cascade = CascadeType.ALL, orphanRemoval = true)`:

```text
ShedProject
 ├── parameters : List<ProjectParameter>   (key, value, unit)
 ├── materials  : List<MaterialItem>       (name, quantity, unit, estimatedCost, suggestedSupplier)
 └── stages     : List<BuildStage>         (stageOrder, title, instructions)
        └── diagrams : List<StageDiagram>  (title, format, contentRef)
```

- Helper methods (`addParameter`, `addMaterial`, `addStage`, `addDiagram`) keep both sides of the parent/child link in sync before Hibernate saves the aggregate root.
- Getter methods return `Collections.unmodifiableList(...)` so callers cannot accidentally mutate internal entity lists.
- On disk, data is stored in `./data/shed-planner-service-db.mv.db`. Tests switch to an in-memory H2 database via `src/test/resources/application-test.yml`.

## 4. Extending Plan Generation

`BasePlanGenerator` is intentionally separated from `ProjectService`. When detailed shed sizing, timber cutting lists, cost calculators, or dynamic SVG blueprints are added later, you only need to enhance or swap `BasePlanGenerator` without changing the controllers, security filter, or database schema.

## 5. Spring Cloud Contract (Consumer & Producer)

This service sits in the middle of the call chain, so it plays **both** roles:

- **Consumer** (`AuthClientContractTest`): Uses `@AutoConfigureStubRunner` to start a local WireMock server loaded with `shed-planner-auth`'s published stubs on a random port, then tests `AuthClient` with both `valid-token` and `invalid-token`.
- **Producer** (`src/test/resources/contracts/projects/*.yml`): Defines contracts for `list_projects`, `list_projects_unauthorized`, `create_project`, and `get_project_by_id`. `BaseContractTest` verifies them via MockMvc and publishes WireMock stubs consumed by `shed-planner-jsf`.

## 6. Testing & Static Analysis Tools

All 8 checks are inherited from the root `pom.xml`:

| Tool | Role in This Module |
| :--- | :--- |
| **Spring Cloud Contract** | Tests both incoming API contracts and outgoing calls to `shed-planner-auth` |
| **Spotless** | Enforces Google Java Format (`mvn spotless:apply`) |
| **SpotBugs + FindSecBugs** | Flags bugs and security weaknesses in compiled bytecode |
| **PMD** | Flags style issues and code smells (`config/pmd-ruleset.xml`) |
| **ArchUnit** | Enforces layering (`Controller` → `Service` → `Repository` → `Domain`), naming, and clean imports |
| **JaCoCo** | Enforces >= 80% line coverage while ignoring Lombok `@Generated` methods |
| **PITest** | Verifies unit tests detect code mutations (`mvn verify`; skip with `-Dpitest.skip=true`) |
| **OWASP Dependency-Check** | Scans dependencies for known CVEs (`mvn verify -Powasp`) |

> **Tip:** Set `NVD_API_KEY` in your environment before running `-Powasp` to avoid slow keyless NVD rate limits.
