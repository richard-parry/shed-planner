# Developer Guide: `shed-planner-service`

This guide gives a high-level overview of `shed-planner-service` (port `8082`). For a class-by-class walkthrough of every process — including project creation, listing, engineering calculations, Gemini/LocalAI image generation, key encryption, and catalog CRUD — see [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md).

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/planner` (108 Java types across 8 packages) with externalized lookup data in `src/main/resources/lookups/`:

```text
src/main/java/com/shedplanner/planner/
  ShedPlannerServiceApplication.java
  config/       AuthServiceProperties, GeminiProperties, LocalAiProperties, LookupProperties,
                RestClientConfig, SecurityConfig, YamlLookupLoader
  security/     AuthenticatedUser, AuthClient, AuthTokenFilter
  controller/   ProjectController, ProjectVisualController, GeminiSettingsController,
                AdminCatalogController, H2ConsoleAuthController, GlobalExceptionHandler
  service/      50 types: Spring beans (LookupStartupLoader, CatalogDataSeeder, CatalogService,
                ProjectService, ProjectMapper, BasePlanGenerator, ApiKeyCryptoService,
                GeminiSettingsService, GeminiImageService, LocalAiImageService,
                ProjectVisualService), engineering calculators, SVG builders, UK planning
                evaluator, checklist builder, prompt builder, lookup/value records, exceptions
  repository/   6 Spring Data JPA repositories
  domain/       12 JPA @Entity classes
  dto/          24 immutable Java record DTOs

src/main/resources/
  application.yml
  lookups/
    uk-span-tables.yml        UK C24 floor/roof/wall stud tables & standard stock lengths
    quickjack-config.yml      QuickJack Pro load assumptions & base plate capacity tiers
    catalog-defaults.yml      Default UK suppliers (6) & materials catalog (42 items)
    uk-planning-rules.yml     UK GPDO 2015 Class E & Building Regulations thresholds
```

ArchUnit (`ArchitectureTest.java`) enforces strict layering: `Controller` → `Service` → `Repository` → `Domain`, with no field injection, no standard-stream access, no generic exceptions, and no package cycles.

## 2. Authentication, Owner Isolation & Admin Access

1. Every request passes through **`AuthTokenFilter`** (`OncePerRequestFilter`) before reaching a controller.
2. For API endpoints, it extracts the `Authorization: Bearer <jwt>` header. For `/h2-console` and `/h2-console/**`, it falls back to the HttpOnly `SHED_H2_TOKEN` cookie issued by `POST /h2-console-auth` (`H2ConsoleAuthController`).
3. **`AuthClient`** calls `POST {shed.auth.common-base-url}/api/v1/auth/introspect` on the external [`common-auth`](https://github.com/richard-parry/auth-service) service (default `http://localhost:9000`) using Spring's `RestClient`. It falls back to legacy `GET {shed.auth.base-url}/api/auth/validate` only if `SHED_AUTH_FALLBACK_ENABLED=true` or `COMMON_AUTH_ENABLED=false`.
4. If valid, `AuthTokenFilter` stores an **`AuthenticatedUser(userId, username)`** in `SecurityContextHolder` with `ROLE_USER` — plus `ROLE_ADMIN` when `username` equals `shed.admin.username` (default `admin`).
5. `SecurityConfig` permits `/actuator/health` and `/h2-console-auth`, requires `ROLE_ADMIN` for `/h2-console/**` and `/api/admin/**`, and requires authentication for all other `/api/**` routes. Failures return JSON `401` (`AuthenticationEntryPoint`) or `403` (`AccessDeniedHandler`).
6. Controllers pass `@AuthenticationPrincipal AuthenticatedUser` down to services so every project, checklist, visual, and Gemini key query enforces strict owner isolation.
7. **H2 Console**: Data persists in `${shed.data-dir}/shed-planner-service-db.mv.db` (`./data` by default). `spring.h2.console.settings.web-allow-others` reads `SHED_H2_WEB_ALLOW_OTHERS` (default `false` for loopback-only local access).

## 3. Relational Data Model (12 JPA Entities on H2)

```text
ShedProject (shed_projects)
 ├── parameters : ProjectParameter (project_parameters)   key, value, unit
 ├── materials  : MaterialItem (material_items)           name, qty, unit, estimatedCost, supplier
 └── stages     : BuildStage (build_stages)               stageOrder, title, instructions
        ├── materials : StageMaterial (stage_materials)   name, qty, unit
        └── diagrams  : StageDiagram (stage_diagrams)     title, format, contentRef (SVG)

ProjectChecklistState (project_checklist_states)   unique (project_id, item_key), owner_id

ProjectVisual (project_visuals, PK = project_id)   owner_id, hero mime/base64, setting, ratio, model
 └── views : ProjectVisualImage (project_visual_images)   ordered multi-angle renders

UserGeminiSetting (user_gemini_settings, PK = owner_id)   AES-256-GCM encrypted key + masked key

Supplier (suppliers)  <──  CatalogMaterial (catalog_materials)   seeded from catalog-defaults.yml
```

## 4. Core Capabilities

### Engineering Plan Generation & Dynamic Diagrams
- **`BasePlanGenerator`** invokes **`ShedPlanCalculator`** (coordinating `UkSpanTables`, `WallPlanCalculator`, `RoofPlanCalculator`, `QuickJackPlanCalculator`, `SheetMaterialCalculator`, `TimberStockOptimizer`, and `StockRunSplitter`) to size bearers, floor joists, wall studs, rafters, birdsmouth notches, sheet layouts, timber stock packs, and optional QuickJack Pro foundation grids.
- **`ShedElevationSvgBuilder`** and **`ShedDiagramBuilder`** generate escaped inline SVGs for front/side elevations and all 5 build stages (including 4 individual wall-framing elevations).
- **`PlanMaterialResolver`** resolves material unit costs and suppliers from the database catalog (`CatalogMaterialRepository`), falling back to `catalog-defaults.yml` if a key is missing.
- **`ProjectMapper.toDetail`** dynamically calculates the cut list (`CutListCalculator`), UK GPDO Class E planning assessment (`UkPlanningPermissionEvaluator`), and interactive DIY checklist (`DiyChecklistBuilder`, hydrated with persisted `ProjectChecklistState` completions).

### Conceptual Image Generation (Gemini & LocalAI Fallback)
- Per-user Gemini API keys are managed via `/api/gemini-settings` and encrypted at rest with **AES-256-GCM** (`ApiKeyCryptoService`, key derived via SHA-256 of `SHED_GEMINI_ENCRYPTION_SECRET`).
- When generating a visual (`POST /api/projects/{id}/visual`), **`ProjectVisualService`** checks whether the user has a saved Gemini API key:
  - **Gemini configured:** Calls Google's **Interactions API** (`POST {baseUrl}/interactions`) sequentially for **4 views** (hero front exterior + reference-grounded rear exterior and 2 interior views). Runtime Gemini errors propagate directly and do **not** silently fall back to LocalAI.
  - **No Gemini key & `SHED_LOCALAI_ENABLED=true`:** Falls back to a Dockerized **LocalAI** OpenAI-compatible endpoint (`POST {baseUrl}/v1/images/generations`) to generate **1 hero exterior view**.
  - **No Gemini key & LocalAI disabled:** Returns `400 GEMINI_KEY_NOT_CONFIGURED`.

### Externalized YAML Lookups & Admin Catalog Seeding
- **`LookupStartupLoader`** loads all 4 YAML files under `src/main/resources/lookups/` (or overrides configured via `SHED_LOOKUP_*` env vars) into thread-safe `AtomicReference` holders at startup.
- **`CatalogDataSeeder`** (`ApplicationRunner`) idempotently seeds default suppliers and materials into H2 without overwriting admin edits. Admins manage both via `/api/admin/suppliers` and `/api/admin/materials` (`CatalogService`).

## 5. Spring Cloud Contract (Consumer & Producer)

- **Token Validation Tests**: `AuthClientTest` verifies `common-auth` introspection and optional fallback behavior. `AuthClientContractTest` remains for the legacy fallback client path.
- **Producer** (14 YAML contracts in `src/test/resources/contracts/` verified via `BaseContractTest`):
  - `projects/` (5): `list_projects`, `list_projects_unauthorized`, `create_project`, `get_project_by_id`, `update_project_checklist`
  - `admin/` (3): `list_suppliers`, `list_suppliers_forbidden`, `list_materials`
  - `gemini/` (6): `get_gemini_settings`, `save_gemini_settings`, `delete_gemini_settings`, `get_project_visual`, `generate_project_visual`, `delete_project_visual`

## 6. Testing & Static Analysis Tools

All 8 checks are inherited from the root `pom.xml`: Spring Cloud Contract, ArchUnit (`ArchitectureTest.java`), and JaCoCo (>= 80% line coverage) run by default; Spotless (`mvn spotless:apply`), SpotBugs + FindSecBugs, PMD (`config/pmd-ruleset.xml`), and PITest (>= 65% mutation threshold; skip with `-Dpitest.skip=true`) run only with `-Pstatic-analysis`; OWASP Dependency-Check runs with `-Powasp`.
