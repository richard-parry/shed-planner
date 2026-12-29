# Developer Guide: `shed-planner-service`

This guide gives a high-level overview of `shed-planner-service` (port `8082`). For a class-by-class walkthrough of every process — including project creation, live preview, in-place editing, engineering calculations, openings, 3D geometry, dual-provider AI (Gemini + LocalAI), live UK price checks, build coach, AI advisors, key encryption, and catalog CRUD — see [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md).

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/planner` (**195 Java types across 8 packages**) with externalized lookup data in `src/main/resources/lookups/`:

```text
src/main/java/com/shedplanner/planner/
  ShedPlannerServiceApplication.java
  config/       8 types: AuthServiceProperties, GeminiProperties, H2SchemaUpgrader,
                LocalAiProperties, LookupProperties, RestClientConfig, SecurityConfig,
                YamlLookupLoader
  security/     3 types: AuthenticatedUser, AuthClient, AuthTokenFilter
  controller/   9 types: AdminCatalogController, GeminiSettingsController,
                GlobalExceptionHandler, H2ConsoleAuthController,
                ProjectAiAdvisorController, ProjectCoachController, ProjectController,
                ProjectPriceCheckController, ProjectVisualController
  service/      98 types: 20 Spring beans (startup/catalog, planning, encryption,
                Gemini & LocalAI image/text/router clients, visual/price-check/coach/
                advisor services), engineering & opening calculators, 3D geometry &
                SVG diagram builders, UK planning & structural screening evaluators,
                AI prompt/codec/parse helpers, value records/enums, and 9 exceptions
  repository/   9 Spring Data JPA repositories
  domain/       15 JPA @Entity classes
  dto/          52 immutable Java record DTOs

src/main/resources/
  application.yml
  lookups/
    uk-span-tables.yml        UK C24 floor/roof/wall stud tables & standard stock lengths
    quickjack-config.yml      QuickJack Pro load assumptions & base plate capacity tiers
    catalog-defaults.yml      Default UK suppliers (11) & materials catalog (76 items)
    uk-planning-rules.yml     UK GPDO 2015 Class E & Building Regulations thresholds
```

ArchUnit (`ArchitectureTest.java`) enforces strict layering: `Controller` → `Service` → `Repository` → `Domain`, with no field injection, no standard-stream access, no generic exceptions, and no package cycles.

## 2. Authentication, Owner Isolation & Admin Access

1. Every request passes through **`AuthTokenFilter`** (`OncePerRequestFilter`) before reaching a controller.
2. For API endpoints, it extracts the `Authorization: Bearer <jwt>` header. For `/h2-console` and `/h2-console/**`, it falls back to the HttpOnly `SHED_H2_TOKEN` cookie issued by `POST /h2-console-auth` (`H2ConsoleAuthController`).
3. **`AuthClient`** calls `POST {shed.auth.common-base-url}/api/v1/auth/introspect` on the external [`common-auth`](https://github.com/richard-parry/auth-service) service (default `http://localhost:9000`) using Spring's `RestClient`. It falls back to legacy `GET {shed.auth.base-url}/api/auth/validate` only if `SHED_AUTH_FALLBACK_ENABLED=true` or `COMMON_AUTH_ENABLED=false`.
4. If valid, `AuthTokenFilter` stores an **`AuthenticatedUser(userId, username)`** in `SecurityContextHolder` with `ROLE_USER` — plus `ROLE_ADMIN` when `username` equals `shed.admin.username` (default `admin`).
5. `SecurityConfig` permits `/actuator/health` and `/h2-console-auth`, requires `ROLE_ADMIN` for `/h2-console/**` and `/api/admin/**`, and requires authentication for all other `/api/**` routes. Failures return JSON `401` (`AuthenticationEntryPoint`) or `403` (`AccessDeniedHandler`).
6. Controllers pass `@AuthenticationPrincipal AuthenticatedUser` down to services so every project, checklist, visual, price check, coach session, AI advisor report, and Gemini setting enforces strict owner isolation.
7. **H2 Console & Schema Upgrade**: Data persists in `${shed.data-dir}/shed-planner-service-db.mv.db` (`./data` by default). `spring.h2.console.settings.web-allow-others` reads `SHED_H2_WEB_ALLOW_OTHERS` (default `false` for loopback-only local access). On startup, **`H2SchemaUpgrader`** automatically widens legacy `VARCHAR(4000)` columns (`build_stages.instructions`, `stage_diagrams.content_ref`, `shed_projects.front_view_svg`, `shed_projects.side_view_svg`) to `VARCHAR(32000)`.

## 3. Relational Data Model (15 JPA Entities on H2)

```text
ShedProject (shed_projects)
 ├── parameters : ProjectParameter (project_parameters)   key, value, unit
 ├── materials  : MaterialItem (material_items)           name, qty, unit, estimatedCost, supplier
 └── stages     : BuildStage (build_stages)               stageOrder, title, instructions (32,000)
        ├── materials : StageMaterial (stage_materials)   name, qty, unit
        └── diagrams  : StageDiagram (stage_diagrams)     title, format, contentRef (SVG, 32,000)

ProjectChecklistState (project_checklist_states)   unique (project_id, item_key), owner_id

ProjectVisual (project_visuals, PK = project_id)   owner_id, hero mime/base64, setting, ratio, model
 └── views : ProjectVisualImage (project_visual_images)   ordered multi-angle renders (4 views)

ProjectPriceCheck (project_price_checks, PK = project_id)   owner_id, region, model, summary, totals, @Lob JSON arrays

ProjectCoachSession (project_coach_sessions, PK = project_id)   owner_id, model, last_interaction_id, @Lob messages_json

ProjectAiReport (project_ai_reports)   unique (project_id, owner_id, report_type), provider_name, model_name, @Lob payload_json

UserGeminiSetting (user_gemini_settings, PK = owner_id)   AES-256-GCM encrypted key, masked key, ai_provider_preference

Supplier (suppliers)  <──  CatalogMaterial (catalog_materials)   seeded from catalog-defaults.yml (11 / 76)
```

## 4. Core Capabilities

### Engineering Plan Generation, Live Preview, In-Place Editing & Diagrams
- **`BasePlanGenerator`** invokes **`ShedPlanCalculator`** (coordinating `UkSpanTables`, `WallPlanCalculator`, `RoofPlanCalculator`, `QuickJackPlanCalculator`, `SheetMaterialCalculator`, `TimberStockOptimizer`, `StockRunSplitter`, `OpeningLayoutEngine`, `OpeningValidator`, `InsulationPlanSupport`, and `RoofFinishPlanSupport`) to size bearers, floor joists, wall studs, rafters, birdsmouth notches, sheet layouts, timber stock packs, insulation/lining, finishes, custom manual doors/windows, and optional QuickJack Pro foundation grids.
- **`ShedElevationSvgBuilder`**, **`ElevationOpeningSvgRenderer`**, **`OpeningsDiagramBuilder`**, **`UpvcOpeningsDiagramSupport`**, **`RoofTrussDiagramBuilder`** (including pitch-aware 7-vertex Birdsmouth Notch & Eaves Seat geometry in `viewBox='0 0 280 174'`), and **`ShedDiagramBuilder`** generate escaped inline SVGs for front/side elevations and all 5 build stages.
- **`ProjectPreviewBuilder`** backs `POST /api/projects/preview` for transient live design previews without saving to H2. **`ProjectUpdateSupport`** backs `PUT /api/projects/{id}` for in-place editing, preserving compatible checklist ticks while clearing stale visuals, price checks, and AI advisor reports when physical design parameters change (only `PLANNING_EXPLAINER` is cleared when metadata or UK planning site fields change).
- **`ProjectMapper.toDetail`** dynamically calculates the cut list (`CutListCalculator`), UK GPDO Class E planning assessment (`UkPlanningPermissionEvaluator`), structural C24 screening (`StructuralScreeningEvaluator`), visual stock cutting bars (`StockCuttingBarBuilder`), 3D geometry (`Shed3dGeometryBuilder`), and interactive DIY checklist (`DiyChecklistBuilder`).

### Dual-Provider AI Architecture (Gemini & LocalAI)
- Per-user Gemini API keys are managed via `/api/gemini-settings` and encrypted at rest with **AES-256-GCM** (`ApiKeyCryptoService`, key derived via SHA-256 of `SHED_GEMINI_ENCRYPTION_SECRET`).
- Users choose an **AI Provider Preference** (`AUTO`, `LOCALAI`, or `GEMINI`) via `PUT /api/gemini-settings/provider`:
  - **`AUTO`**: uses Gemini when a key is saved, otherwise falls back to LocalAI when `SHED_LOCALAI_ENABLED=true`.
  - **`GEMINI`**: requires a saved Gemini key and never falls back to LocalAI.
  - **`LOCALAI`**: routes directly to LocalAI when `SHED_LOCALAI_ENABLED=true` (even if a Gemini key is saved).
- **Shared Text Layer**: `AiTextProvider` (`AiChatMessage`, `AiTextRequest`, `AiTextResponse`) is implemented by `GeminiTextService` (Gemini Interactions API with JSON schema `response_format`) and `LocalAiTextService` (OpenAI-compatible `POST /v1/chat/completions` with `response_format: {"type":"json_object"}`), coordinated by `AiTextRouterService` and `AiJsonParseSupport`.
- **4-View Concept Visuals (`POST /api/projects/{id}/visual`)**: Generates **4 views** (2 exterior + 2 interior) on **both** Gemini (views 2–4 reference-grounded against the hero image) and LocalAI (`flux.1-dev-ggml` with self-contained prompts and a deterministic project-derived `seed`).
- **AI Shed Build Coach (`POST /api/projects/{id}/coach`)**: Uses Gemini stateful Interactions (`previous_interaction_id` with automatic expiry recovery) or LocalAI `/v1/chat/completions` with up to 8 persisted messages (`lastInteractionId = null`).
- **4 Dual-Provider AI Advisors (`/api/projects/{id}/ai/*`)**: `ProjectAiAdvisorService` persists `DESIGN_AUDIT`, `MATERIAL_SUBSTITUTIONS` (catalog-grounded via `CatalogService`), `WEEKEND_SCHEDULE`, and `PLANNING_EXPLAINER` (with copyable Neighbour Courtesy Note) in `project_ai_reports`.
- **Live UK Material Price Check (`POST /api/projects/{id}/price-check`)**: Calls Gemini (`gemini-helium`) with `google_search` grounding and structured JSON output; always requires a saved Gemini API key.

### Externalized YAML Lookups & Admin Catalog Seeding
- **`LookupStartupLoader`** loads all 4 YAML files under `src/main/resources/lookups/` (or overrides configured via `SHED_LOOKUP_*` env vars) into thread-safe `AtomicReference` holders at startup.
- **`CatalogDataSeeder`** (`ApplicationRunner`) idempotently seeds **11 UK suppliers** and **76 catalog materials** into H2 without overwriting admin edits. Admins manage both via `/api/admin/suppliers` and `/api/admin/materials` (`CatalogService`).

## 5. Spring Cloud Contract (Consumer & Producer)

- **Token Validation Tests**: `AuthClientTest` verifies `common-auth` introspection and optional fallback behavior. `AuthClientContractTest` remains for the legacy fallback client path.
- **Producer** (**35 YAML contracts** in `src/test/resources/contracts/` verified via `BaseContractTest`):
  - `projects/` (7): `list_projects`, `list_projects_unauthorized`, `preview_project`, `create_project`, `get_project_by_id`, `update_project`, `update_project_checklist`
  - `admin/` (3): `list_suppliers`, `list_suppliers_forbidden`, `list_materials`
  - `gemini/` (25):
    - Settings (4): `get_gemini_settings`, `save_gemini_settings`, `update_ai_provider`, `delete_gemini_settings`
    - Visuals (3): `get_project_visual`, `generate_project_visual`, `delete_project_visual`
    - Live UK Price Check (3): `get_project_price_check`, `run_project_price_check`, `delete_project_price_check`
    - AI Build Coach (3): `get_project_coach`, `ask_project_coach`, `delete_project_coach`
    - 4 AI Advisors (12): `{get,run,delete}_design_audit`, `{get,run,delete}_material_substitutions`, `{get,run,delete}_weekend_schedule`, `{get,run,delete}_planning_explainer`

## 6. Testing, Static Analysis & Javadocs

All quality gates are inherited from the root `pom.xml`:
- **Default (`mvn test` / `mvn verify`)**: Spring Cloud Contract, ArchUnit (`ArchitectureTest.java`), and JaCoCo (>= 80% line coverage).
- **Static analysis (`mvn verify -Pstatic-analysis`)**: Spotless (`mvn spotless:apply`), SpotBugs + FindSecBugs (`config/spotbugs-exclude.xml`), PMD (`config/pmd-ruleset.xml`), and PITest (>= 65% mutation threshold; skip with `-Dpitest.skip=true`).
- **OWASP Dependency-Check**: `mvn verify -Powasp`.
- **Javadoc convention**: Every non-trivial Java method (everything beyond simple single-field getters/setters) must have Javadocs explaining both its use and implementation. Verify with:
  ```bash
  mvn -pl shed-planner-service javadoc:javadoc -Dshow=private -DfailOnError=true
  ```
  *(On Windows PowerShell, quote `-D...` arguments: `"-Dshow=private" "-DfailOnError=true"`.)*
