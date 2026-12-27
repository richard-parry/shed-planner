# Detailed Developer Guide: `shed-planner-service`

This guide documents every production class in `shed-planner-service` (`com.shedplanner.planner`, **109 Java types** across 8 packages) and traces every process end to end at the class and method level. For a high-level overview, see [DEV_GUIDE.md](DEV_GUIDE.md).

---

## 1. Runtime Configuration (`application.yml`)

| Property | Env Var | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `server.port` | — | `8082` | Embedded Tomcat HTTP port |
| `shed.data-dir` | `SHED_DATA_DIR` | `./data` | H2 database directory (e.g., `/app/data` when overridden in containers) |
| `shed.admin.username` | `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` |
| `shed.h2.cookie-secure` | `SHED_H2_COOKIE_SECURE` | `false` | `Secure` flag on `SHED_H2_TOKEN` cookie |
| `spring.h2.console.settings.web-allow-others` | `SHED_H2_WEB_ALLOW_OTHERS` | `false` | `false` by default (loopback-only local access) |
| `shed.auth.common-base-url` | `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL for external [`common-auth`](https://github.com/richard-parry/auth-service) |
| `shed.auth.common-enabled` | `COMMON_AUTH_ENABLED` | `true` | Enables `common-auth` token introspection |
| `shed.auth.fallback-enabled` | `SHED_AUTH_FALLBACK_ENABLED` | `false` | Enables optional legacy auth fallback |
| `shed.auth.base-url` | `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback auth base URL |
| `shed.lookups.uk-span-tables` | `SHED_LOOKUP_UK_SPAN_TABLES` | `classpath:lookups/uk-span-tables.yml` | UK C24 timber span tables & stock lengths |
| `shed.lookups.quickjack-config` | `SHED_LOOKUP_QUICKJACK_CONFIG` | `classpath:lookups/quickjack-config.yml` | QuickJack Pro load assumptions & plate tiers |
| `shed.lookups.catalog-defaults` | `SHED_LOOKUP_CATALOG_DEFAULTS` | `classpath:lookups/catalog-defaults.yml` | Seeded suppliers & catalog materials |
| `shed.lookups.uk-planning-rules` | `SHED_LOOKUP_UK_PLANNING_RULES` | `classpath:lookups/uk-planning-rules.yml` | GPDO 2015 Class E & Building Regs thresholds |
| `shed.gemini.base-url` | `SHED_GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Gemini Interactions API base URL |
| `shed.gemini.model` | `SHED_GEMINI_MODEL` | `gemini-nano-banana-2.1` | Image generation model |
| `shed.gemini.api-revision` | `SHED_GEMINI_API_REVISION` | `2026-05-20` | `Api-Revision` HTTP header |
| `shed.gemini.encryption-secret` | `SHED_GEMINI_ENCRYPTION_SECRET` | Base64 dev secret | Seed string hashed via SHA-256 to derive AES-256-GCM key |
| `shed.gemini.connect-timeout-seconds` / `read-timeout-seconds` | — | `15` / `120` | HTTP timeouts for Gemini |
| `shed.localai.enabled` | `SHED_LOCALAI_ENABLED` | `true` | Enables LocalAI fallback when a user has no Gemini key |
| `shed.localai.base-url` | `SHED_LOCALAI_BASE_URL` / `SPRING_AI_OPENAI_BASE_URL` | `http://localhost:8085` | LocalAI OpenAI-compatible base URL |
| `shed.localai.model` | `SHED_LOCALAI_MODEL` | `flux.1-dev-ggml` | Model ID sent to `/v1/images/generations` |
| `shed.localai.api-key` | `SHED_LOCALAI_API_KEY` / `SPRING_AI_OPENAI_API_KEY` | `""` | Optional Bearer token sent to LocalAI |
| `shed.localai.connect-timeout-seconds` / `read-timeout-seconds` | `SHED_LOCALAI_CONNECT_TIMEOUT_SECONDS` / `SHED_LOCALAI_READ_TIMEOUT_SECONDS` | `15` / `300` | HTTP timeouts for LocalAI |

---

## 2. Complete Class Catalog (109 Types)

### `com.shedplanner.planner` (1)
- `ShedPlannerServiceApplication` (`@SpringBootApplication`, `@EnableConfigurationProperties({AuthServiceProperties, GeminiProperties, LocalAiProperties, LookupProperties})`)

### `com.shedplanner.planner.config` (7)
- `AuthServiceProperties` (record) — `baseUrl`, `commonBaseUrl`, `commonEnabled`, `fallbackEnabled` (`effectiveCommonBaseUrl()`)
- `GeminiProperties` (record) — `baseUrl`, `model`, `apiRevision`, `encryptionSecret`, `connectTimeoutSeconds`, `readTimeoutSeconds`
- `LocalAiProperties` (record) — `enabled`, `baseUrl`, `model`, `apiKey`, `connectTimeoutSeconds`, `readTimeoutSeconds`
- `LookupProperties` (record) — 4 YAML path fields + `resolve*()` helpers
- `RestClientConfig` (`@Configuration`) — exposes qualified `RestClient` beans: `commonAuthRestClient` (`2s` connect / `3s` read), `authRestClient` (legacy fallback), `geminiRestClient` (connect/read timeouts), `localAiRestClient` (connect/read timeouts)
- `SecurityConfig` (`@Configuration`, `@EnableWebSecurity`) — stateless JWT filter chain, `SAMEORIGIN` framing, JSON `401`/`403` handlers, RBAC rules
- `YamlLookupLoader` (final utility) — `loadClasspath(path, Class<T>)`, `load(Resource, Class<T>)` using `YamlMapFactoryBean` + Jackson `ObjectMapper.convertValue`

### `com.shedplanner.planner.security` (3)
- `AuthenticatedUser` (record) — `(String userId, String username)`
- `AuthClient` (`@Component`, injects `commonAuthRestClient` + optional legacy `authRestClient`) — `validateBearerToken(String)` calls `POST /api/v1/auth/introspect` on `common-auth` (with optional legacy fallback to `GET /api/auth/validate`)
- `AuthTokenFilter` (`@Component`, extends `OncePerRequestFilter`) — reads `Authorization: Bearer` (or `SHED_H2_TOKEN` cookie on `/h2-console/**`), validates via `AuthClient`, grants `ROLE_USER` + conditional `ROLE_ADMIN`

### `com.shedplanner.planner.controller` (6)
- `ProjectController` (`/api/projects`) — `GET /`, `POST /`, `GET /{id}`, `PUT /{id}/checklist`
- `ProjectVisualController` (`/api/projects/{id}/visual`) — `GET /`, `POST /`, `DELETE /`
- `GeminiSettingsController` (`/api/gemini-settings`) — `GET /`, `PUT /`, `DELETE /`
- `AdminCatalogController` (`/api/admin`) — suppliers CRUD (`/suppliers`, `/suppliers/{id}`) & materials CRUD (`/materials`, `/materials/{id}`)
- `H2ConsoleAuthController` — `POST /h2-console-auth` (`303 See Other` + `SHED_H2_TOKEN` cookie)
- `GlobalExceptionHandler` (`@RestControllerAdvice`) — maps domain, validation, Gemini, and LocalAI exceptions to `ErrorResponse`

### `com.shedplanner.planner.domain` (12 JPA `@Entity` Classes)
| Entity | Table | Primary Key | Relationships & Notes |
| :--- | :--- | :--- | :--- |
| `ShedProject` | `shed_projects` | `UUID id` | `owner_id`, `name(120)`, `description(1000)`, timestamps, `front_view_svg(4000)`, `side_view_svg(4000)`; `@OneToMany` cascade ALL + orphanRemoval: `parameters`, `materials`, `stages` (`@OrderBy("stageOrder ASC")`) |
| `ProjectParameter` | `project_parameters` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `param_key(80)`, `param_value(200)`, `unit(40)` |
| `MaterialItem` | `material_items` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `name(150)`, `quantity(10,2)`, `unit(40)`, `estimated_cost(12,2)`, `suggested_supplier(150)` |
| `BuildStage` | `build_stages` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `stage_order`, `title(150)`, `instructions(4000)`; `@OneToMany`: `materials`, `diagrams` |
| `StageMaterial` | `stage_materials` | `UUID id` | `@ManyToOne(LAZY)` `stage_id`, `name(150)`, `quantity(10,2)`, `unit(40)` |
| `StageDiagram` | `stage_diagrams` | `UUID id` | `@ManyToOne(LAZY)` `stage_id`, `title(150)`, `format(40)`, `content_ref(4000)` |
| `ProjectChecklistState` | `project_checklist_states` | `UUID id` | Unique `(project_id, item_key)`; `owner_id(64)`, `item_key(80)`, `updated_at` |
| `ProjectVisual` | `project_visuals` | `UUID projectId` (assigned) | `owner_id(64)`, `mime_type(64)`, `@Lob image_base64`, `setting_note(300)`, `aspect_ratio(16)`, `model_name(64)`, `prompt_used(2000)`, `generated_at`; `@OneToMany` `views` (`@OrderBy("viewOrder ASC")`) |
| `ProjectVisualImage` | `project_visual_images` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `view_order`, `view_key(64)`, `view_label(120)`, `view_category(32)`, `mime_type(64)`, `@Lob image_base64`, `prompt_used(2000)` |
| `UserGeminiSetting` | `user_gemini_settings` | `String ownerId` (assigned) | `encrypted_api_key(1024)`, `masked_api_key(32)`, `updated_at` |
| `Supplier` | `suppliers` | `UUID id` | `name(150, unique)`, `category(40)`, `website(255)`, `notes(500)` |
| `CatalogMaterial` | `catalog_materials` | `UUID id` | `material_key(80, unique)`, `display_name(150)`, `category(40)`, `unit(40)`, `unit_cost(12,2)`, `@ManyToOne(EAGER, optional=false)` `supplier_id` |

### `com.shedplanner.planner.repository` (6 Interfaces)
- `ShedProjectRepository` — `findByOwnerIdOrderByCreatedAtDesc(String)`, `findByIdAndOwnerId(UUID, String)`
- `ProjectChecklistStateRepository` — `findByProjectIdAndOwnerId`, `findByProjectIdAndOwnerIdAndItemKey`, `deleteByProjectIdAndOwnerIdAndItemKey`
- `ProjectVisualRepository` — `findByProjectIdAndOwnerId(UUID, String)`
- `UserGeminiSettingRepository` — standard `JpaRepository<UserGeminiSetting, String>`
- `SupplierRepository` — `findAllByOrderByNameAsc()`, `existsByName`, `findByName`
- `CatalogMaterialRepository` — `findAllByOrderByDisplayNameAsc()`, `findByMaterialKey`, `existsByMaterialKey`, `existsBySupplierId`

### `com.shedplanner.planner.dto` (24 Records)
- **Requests (Jakarta Validation)**: `CreateProjectRequest`, `ProjectParameterDto`, `UpdateChecklistItemRequest` (`itemKey` pattern `^[a-z0-9_]+$`), `GenerateVisualRequest` (`settingNote <= 250`, `aspectRatio` in `""|16:9|4:3|3:2|1:1`), `SaveGeminiKeyRequest` (`10..256` chars), `SaveSupplierRequest`, `SaveCatalogMaterialRequest` (`unitCost >= 0.00`).
- **Responses**: `ProjectSummaryDto`, `ProjectDetailDto`, `MaterialItemDto`, `BuildStageDto`, `StageMaterialDto`, `StageDiagramDto`, `CutListItemDto`, `UkPlanningAssessmentDto`, `PlanningRuleCheckDto`, `DiyChecklistDto`, `ChecklistItemDto`, `ProjectVisualDto`, `ProjectVisualViewDto`, `GeminiKeyStatusDto`, `SupplierDto`, `CatalogMaterialDto`, `ErrorResponse`.

### `com.shedplanner.planner.service` (50 Types)
- **Spring Beans (11)**: `LookupStartupLoader`, `CatalogDataSeeder`, `CatalogService`, `ProjectService`, `ProjectMapper`, `BasePlanGenerator`, `ApiKeyCryptoService`, `GeminiSettingsService`, `GeminiImageService`, `LocalAiImageService`, `ProjectVisualService`.
- **Calculators, Builders & Helpers (20)**: `CatalogSupport`, `ShedPlanCalculator`, `WallPlanCalculator`, `RoofPlanCalculator`, `QuickJackPlanCalculator`, `UkSpanTables`, `SheetMaterialCalculator`, `TimberStockOptimizer`, `StockRunSplitter`, `CutListCalculator`, `PlanMaterialResolver`, `StageInstructionBuilder`, `ShedDiagramBuilder`, `ShedElevationSvgBuilder`, `UnitFormatSupport`, `WallWindowLayout`, `UkPlanningPermissionEvaluator`, `DiyChecklistBuilder`, `ProjectVisualSupport`, `ShedVisualPromptBuilder`.
- **Value Records & Enums (11)**: `ShedParameters`, `ShedCalculationResult`, `GeneratedImage`, `UkPlanningInputs`, `CatalogDefaultsData`, `QuickJackLookupData`, `UkSpanTableData`, `UkPlanningRulesData`, `WallFrameSpec`, `WallFace`, `ElevationSlope`.
- **Exceptions (8)**: `ProjectNotFoundException`, `CatalogNotFoundException`, `CatalogConflictException`, `GeminiKeyNotConfiguredException`, `GeminiInvalidKeyException`, `GeminiRateLimitException`, `GeminiIntegrationException`, `LocalAiIntegrationException`.

---

## 3. Process-by-Process Class-Level Walkthroughs

### 3.1 Startup Lookup Loading & Idempotent Catalog Seeding
1. **Static fallback defaults**: `UkSpanTables.DATA`, `QuickJackPlanCalculator.DATA`, `CatalogDataSeeder.CATALOG_DEFAULTS`, and `UkPlanningPermissionEvaluator.RULES` each initialize an `AtomicReference` via `YamlLookupLoader.loadClasspath(...)` so pure unit tests work without a Spring context.
2. **`LookupStartupLoader`** (Spring `@Component`, constructor runs before `ApplicationRunner`s) resolves the 4 paths from `LookupProperties` via `ResourceLoader` and updates each `AtomicReference`:
   - `uk-span-tables.yml` → `UkSpanTableData` (wall studs 2x2/2x3/2x4, 6 floor joists, 6 flat-roof joists, 6 pitched rafters, stud spacing limits, stock lengths `[2.4, 3.0, 3.6, 4.2, 4.8]m`).
   - `quickjack-config.yml` → `QuickJackLookupData` (dead/live/snow kg/m² assumptions + 4 base plate tiers: 6"/150mm 275kg, 8"/200mm 500kg, 10"/250mm 750kg, 12"/300mm 1000kg).
   - `catalog-defaults.yml` → `CatalogDefaultsData` (6 UK suppliers, 42 materials).
   - `uk-planning-rules.yml` → `UkPlanningRulesData` (GPDO 2015 Class E limits + Building Regs 15/30 m² + advisory notes).
3. **`CatalogDataSeeder.run`** (`ApplicationRunner`, `@Transactional`): calls `seedDefaults()`, checking `supplierRepository.findByName` and `catalogMaterialRepository.existsByMaterialKey` so existing admin modifications are never overwritten.

### 3.2 Request Authentication, Owner Isolation & Admin RBAC
1. `SecurityConfig.securityFilterChain` disables CSRF, sets `X-Frame-Options: SAMEORIGIN`, sets `SessionCreationPolicy.STATELESS`, permits `/actuator/health` and `/h2-console-auth`, enforces `hasRole("ADMIN")` on `/h2-console/**` and `/api/admin/**`, requires authentication for `/api/**`, and installs `AuthTokenFilter`.
2. `AuthTokenFilter.doFilterInternal` extracts `Authorization: Bearer <token>` (or `SHED_H2_TOKEN` cookie on `/h2-console` and `/h2-console/*`), calls `AuthClient.validateBearerToken(token)` → `POST {shed.auth.common-base-url}/api/v1/auth/introspect` on external [`common-auth`](https://github.com/richard-parry/auth-service) (falling back to legacy `GET {shed.auth.base-url}/api/auth/validate` only when enabled), and sets `SecurityContextHolder` with `AuthenticatedUser(userId, username)` and `ROLE_USER` (+ `ROLE_ADMIN` if `username.equals(shed.admin.username)`).
3. `H2ConsoleAuthController` (`POST /h2-console-auth`) validates the form-encoded `token` via `AuthClient`, returns `401` (invalid) or `403` (non-admin), otherwise sets HttpOnly `SHED_H2_TOKEN` (`Path=/h2-console`, `SameSite=Lax`, `Secure=${shed.h2.cookie-secure}`) and responds `303 See Other` → `/h2-console`.
4. **H2 Console Access**: `spring.h2.console.settings.web-allow-others` (`SHED_H2_WEB_ALLOW_OTHERS`) defaults to `false` (loopback-only local access).

### 3.3 Create Project (`POST /api/projects`)
```text
Client (Bearer JWT + CreateProjectRequest)
  └─> AuthTokenFilter ──> AuthClient ──> common-auth (/api/v1/auth/introspect)
  └─> ProjectController.createProject(@AuthenticationPrincipal AuthenticatedUser, @Valid CreateProjectRequest)
        └─> ProjectService.createProject(userId, request)  [@Transactional]
              ├─> constructs ShedProject(ownerId, trimmedName, trimmedDesc, now, now)
              ├─> attaches ProjectParameter rows via project.addParameter(...)
              ├─> BasePlanGenerator.populateStarterPlan(project)
              │     ├─> ShedParameters.fromProject(project)
              │     ├─> ShedPlanCalculator.calculate(params) ──> ShedCalculationResult
              │     ├─> catalogMaterialRepository.findAll() ──> Map<materialKey, CatalogMaterial>
              │     ├─> ShedElevationSvgBuilder.buildFrontViewSvg / buildSideViewSvg
              │     ├─> Stage 1: Foundation & Base (+ 1 SVG)
              │     ├─> Stage 2: Floor Framing & Decking (+ 1 SVG)
              │     ├─> Stage 3: Wall Framing & 9mm OSB Sheathing (+ 4 wall SVGs)
              │     ├─> Stage 4: Roof Structure, 18mm OSB & Weatherproofing (+ 1 SVG)
              │     ├─> Stage 5: Breather Membrane & Exterior Cladding (+ 1 SVG)
              │     └─> Structural screws added to BOM & split across Stages 3 and 4
              ├─> projectRepository.save(project)  [cascades all children]
              └─> ProjectMapper.toDetail(saved, Set.of()) ──> 201 Created ProjectDetailDto
```

**Inside `ShedPlanCalculator.calculate(ShedParameters)`**:
1. **Parameter normalization (`ShedParameters.fromProject`)**: Clamps `width` (1–12m, default 2.4), `length` (1–20m, default 3.0), `height` (1.8–4.0m, default 2.2); snaps `stud_spacing` `>= 500` to `600mm` else `400mm`; parses base, roof, cladding, roofing, floor decking, floor support strategy, flat-roof fall direction, door placement, `include_windows`, `front_wall`, `window_placement`.
2. **Floor supports & bearers (`UkSpanTables`, `StockRunSplitter`, `TimberStockOptimizer`)**:
   - `supportsPerBearer = max(2, ceil(length / 1.5) + 1)`.
   - Compares `deeperTimberOption` (fewer bearer rows, deeper joists up to 47x225) vs `moreSupportsOption` (extra bearer rows targeting `max2x4FloorSpan`). Solid bases use `Solid Base Bearing` (0 supports).
   - Non-solid, non-QuickJack bases pack `100x100mm` bearer runs into standard stock lengths (`2.4–4.8m`) via `StockRunSplitter` + `TimberStockOptimizer`.
3. **Floor joists & decking (`TimberStockOptimizer`, `SheetMaterialCalculator`)**:
   - `floorJoistCount = ceil(length / spacingM) + 1`, `joistHangerCount = floorJoistCount * 2`.
   - Packs rim joists, internal joists, and 1–2 noggin rows (`width > 2.4m` → 2 rows).
   - Computes `18mm OSB` (`2.44x1.22m`, 10% waste) or `22mm Flooring Boards` (`2.40x0.60m`, 10% waste) + `floorDeckPlan`.
4. **Roof geometry (`RoofPlanCalculator.computeRoof`)**:
   - Adds `0.30m` overhang on every side.
   - 4 modes: **Flat Roof** (`atan(0.15 / slopeSpan)` clamped `1.5°–9.5°` across width or length; `selectFlatRoofJoist`), **Pent / Lean-To** (`10.0°` across width; `selectFlatRoofJoist`), **Barn / Gambrel** (`60°` lower 25% + `20°` upper 75%; `selectPitchedRoofRafter`), **Apex** (`22.5°` across half-width; `selectPitchedRoofRafter`).
   - Flags single-span purlin warnings (`exceedsFlatRoofSingleSpan` / `exceedsPitchedRoofSingleSpan`).
   - Calculates `osb18RoofSheets` and resolves `roofCoveringKey` (`roofing_epdm`, `roofing_metal`, `roofing_felt_shingles`, `roofing_liquid`, or `roofing_felt`).
5. **Wall framing (`WallPlanCalculator.computeWalls`, `WallFrameSpec`, `WallWindowLayout`)**:
   - Selects stud section via `UkSpanTables.selectWallStud` (2x2 / 2x3 / 2x4).
   - Computes mono-pitch `WallHeightSpec` (high/low wall heights, 3-plate deduction, tapered stud step per bay).
   - Counts windows (`600x600mm`) across faces via `WallWindowLayout`, accounts for door opening (`850x1900mm`), and packs sole/double-top/raked plates, studs, headers/jacks, and noggins.
   - Calculates `osb9WallSheets`, net `claddingAreaM2` (15% waste for feather edge, 10% otherwise), `breatherMembraneRolls` (`37.5m²`/roll), and `claddingNailPacks`.
6. **Birdsmouth & roof timber (`RoofPlanCalculator.computeBirdsmouth`)**: Caps notch depth at `rafterDepth / 3` (`min 10mm`); packs rafters, gambrel uppers, ridge board, collar/ceiling ties, and eaves blocking noggins.
7. **QuickJack Pro (optional, `QuickJackPlanCalculator.calculate`)**: Computes support grid (`rows × cols`), bracket counts (4 corner, perimeter T, interior cross), total dead+live+snow load (kg), load/jack, and smallest compliant `PlateTier` (6"–12"; flags `exceedsPlateCapacity` if `> 1000kg/jack`).
8. **Material resolution (`PlanMaterialResolver.addItem`)**: Looks up each `materialKey` in the DB catalog map, falls back to `CatalogDataSeeder.defaults()`, then falls back to `£10 / Travis Perkins`, adding/aggregating rows on both `ShedProject.materials` and `BuildStage.materials`.

### 3.4 List Projects for a User (`GET /api/projects`)
```text
Client (Bearer JWT)
  └─> AuthTokenFilter ──> sets AuthenticatedUser(userId, username)
  └─> ProjectController.listProjects(@AuthenticationPrincipal AuthenticatedUser)
        └─> ProjectService.listProjectsForUser(user.userId())  [@Transactional(readOnly = true)]
              ├─> projectRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId)  [owner-isolated query]
              └─> maps each ShedProject via ProjectMapper.toSummary(project)
                    ├─> if stored frontViewSvg/sideViewSvg is null/blank (legacy row):
                    │     regenerates via ShedParameters + ShedPlanCalculator + ShedElevationSvgBuilder
                    └─> returns ProjectSummaryDto(id, name, description, createdAt, frontViewSvg, sideViewSvg)
```

### 3.5 Get Project Detail (`GET /api/projects/{id}`)
1. `ProjectController.getProject` → `ProjectService.getProjectForUser(id, user.userId())` (`@Transactional(readOnly = true)`).
2. Calls `projectRepository.findByIdAndOwnerId(id, ownerId)` — returns `404 NOT_FOUND` (`ProjectNotFoundException`) if absent or owned by a different user.
3. Loads completed checklist keys from `checklistStateRepository.findByProjectIdAndOwnerId(id, ownerId)`.
4. `ProjectMapper.toDetail(project, completedKeys)` returns persisted `parameters`, `materials`, and `stages`, and **dynamically recomputes**:
   - `cutList` via `CutListCalculator.buildCutList(params, calc)` (Stage 1–4 cut schedules, birdsmouth notes, offcut noggin sourcing).
   - `ukPlanningAssessment` via `UkPlanningInputs.fromProject(project)` + `UkPlanningPermissionEvaluator.evaluate(params, calc, inputs)` (7 GPDO Class E / Building Regs checks → `NOT_CHECKED`, `LIKELY_PERMITTED_DEVELOPMENT`, `LIKELY_PERMITTED_WITH_CHECKS`, or `PLANNING_PERMISSION_LIKELY_REQUIRED`).
   - `diyChecklist` via `DiyChecklistBuilder.build(params, calc, completedKeys)` (4 tailored lists hydrated with `completed = done.contains(itemKey)`).

### 3.6 Update DIY Checklist (`PUT /api/projects/{id}/checklist`)
1. `ProjectController.updateChecklistItem` validates `UpdateChecklistItemRequest(itemKey, completed)`.
2. `ProjectService.updateChecklistItem` (`@Transactional`):
   - Verifies ownership via `projectRepository.findByIdAndOwnerId` (`404` otherwise).
   - If `completed == true`: upserts `ProjectChecklistState(projectId, ownerId, itemKey, Instant.now())`.
   - If `completed == false`: calls `checklistStateRepository.deleteByProjectIdAndOwnerIdAndItemKey`.
   - Reloads all completed keys and returns `projectMapper.toDiyChecklist(project, keys)`.

### 3.7 Generate Conceptual Images — Google Gemini vs LocalAI (`GET/POST/DELETE /api/projects/{id}/visual`)
```text
POST /api/projects/{id}/visual  (GenerateVisualRequest: settingNote, aspectRatio; defaults "", "16:9")
  └─> ProjectVisualController.generateVisual
        └─> ProjectVisualService.generateVisualForUser(projectId, ownerId, request)  [@Transactional]
              ├─> requireOwnedProject(projectId, ownerId)  [404 if missing/unowned]
              ├─> apiKey = geminiSettingsService.findDecryptedApiKey(ownerId)
              │
              ├─> [BRANCH A: apiKey is present]  ──> Google Gemini (NO fallback to LocalAI on error!)
              │     └─> ProjectVisualSupport.generateGeminiViews(...)
              │           ├─> ShedVisualPromptBuilder.geminiViews()  [4 views sequentially]
              │           │     1. exterior_front_angle  (EXTERIOR, usesReferenceImage=false)  [HERO]
              │           │     2. exterior_rear_side    (EXTERIOR, usesReferenceImage=true)
              │           │     3. interior_from_door    (INTERIOR, usesReferenceImage=true)
              │           │     4. interior_toward_door  (INTERIOR, usesReferenceImage=true)
              │           └─> GeminiImageService.generateImage(apiKey, prompt, aspectRatio, heroRef?)
              │                 ├─> POST {shed.gemini.base-url}/interactions
              │                 │     Headers: x-goog-api-key, Api-Revision, Content-Type: application/json
              │                 │     Body (hero):     InteractionRequest(model, prompt, {type:"image", aspect_ratio, image_size:"1K"})
              │                 │     Body (views 2-4): MultimodalInteractionRequest(model, [TextInputPart, ImageInputPart(hero)], ImageFormat)
              │                 ├─> Parses $.steps[*] (type="model_output") -> content[*] (type="image") [last image]
              │                 ├─> Whitelists mime_type (image/png, image/jpeg, image/webp; default image/png)
              │                 └─> Errors: 401/403 -> GeminiInvalidKeyException (400),
              │                             429     -> GeminiRateLimitException (429),
              │                             other   -> GeminiIntegrationException (502)
              │
              ├─> [BRANCH B: apiKey empty AND localAiProperties.enabled() == true]  ──> LocalAI Fallback
              │     └─> ProjectVisualSupport.generateLocalAiView(...)
              │           ├─> Takes hero view only (exterior_front_angle)
              │           └─> LocalAiImageService.generateImage(prompt, aspectRatio)
              │                 ├─> POST {shed.localai.base-url}/v1/images/generations
              │                 │     Headers: Content-Type: application/json (+ optional Authorization: Bearer <apiKey>)
              │                 │     Body: ImageGenerationRequest(model, prompt, n=1, size, response_format="b64_json")
              │                 │     Size mapping: 4:3->1024x768, 3:2->960x640, 1:1->1024x1024, default/16:9->1024x576
              │                 ├─> Parses $.data[0].b64_json (strips optional data:<mime>;base64, prefix & whitelists MIME)
              │                 └─> Errors: any HTTP/network/parse failure -> LocalAiIntegrationException (502)
              │
              ├─> [BRANCH C: apiKey empty AND localAiProperties.enabled() == false]
              │     └─> throws GeminiKeyNotConfiguredException (400 GEMINI_KEY_NOT_CONFIGURED)
              │
              └─> Upserts ProjectVisual (PK = projectId) + visual.replaceViews(generatedViews)
                    └─> visualRepository.save(visual) ──> ProjectVisualSupport.toDto(...) ──> 200 OK
```
- **Important nuance**: LocalAI fallback only triggers when **no Gemini API key is configured** for the user. If the user *has* saved a key and Google returns `401`, `429`, or `502`, the error surfaces directly instead of silently switching providers.
- **`GET /api/projects/{id}/visual`**: Verifies ownership, queries `visualRepository.findByProjectIdAndOwnerId`, and returns `200 ProjectVisualDto` or `204 No Content`. Legacy rows with empty `views` synthesize 1 `exterior_front_angle` entry from the parent `ProjectVisual`.
- **`DELETE /api/projects/{id}/visual`**: Verifies ownership, deletes `ProjectVisual` (cascading `project_visual_images`), and returns `204 No Content`.
- **Prompt construction (`ShedVisualPromptBuilder.buildViewPrompt`)**: Combines dimensions, roof type (including computed flat-roof slope angle), cladding, roofing, base material, front-wall orientation, door placement, window placement (or windowless), project description, garden setting note (defaulting to a neat British back garden), and interior/exterior composition instructions (including `floorDecking`, exposed studs, and 9mm OSB3 sheathing for interior views).

### 3.8 Gemini API Key Settings (`GET/PUT/DELETE /api/gemini-settings`)
- `GeminiSettingsController` → `GeminiSettingsService` → `UserGeminiSettingRepository` + `ApiKeyCryptoService` + `LocalAiProperties`.
- **`ApiKeyCryptoService`**:
  - Rejects blank `shed.gemini.encryption-secret` at startup (`IllegalStateException`).
  - Derives a 256-bit AES key via `SHA-256(secret UTF-8)`.
  - `encrypt(plaintext)`: generates a random 12-byte IV (`SecureRandom`), encrypts with `AES/GCM/NoPadding` (`128-bit` tag), returns `Base64(iv || ciphertext+tag)`.
  - `decrypt(encoded)`: slices first 12 bytes as IV and decrypts the remainder.
  - `maskKey(apiKey)`: `"****"` if null or trimmed length `<= 8`, else `first4 + "..." + last4`.
- `GET` returns `GeminiKeyStatusDto(configured, maskedKey, updatedAt, localAiEnabled, localAiModel)` — never returns plaintext or ciphertext.
- `PUT` validates `10..256` chars, encrypts, masks, upserts `UserGeminiSetting` (PK `ownerId`), and returns status.
- `DELETE` removes `UserGeminiSetting` if present → `204 No Content`.

### 3.9 Admin Catalog CRUD (`/api/admin/suppliers`, `/api/admin/materials`)
- Protected by `hasRole("ADMIN")` in `SecurityConfig`.
- `AdminCatalogController` → `CatalogService` → `CatalogSupport`, `SupplierRepository`, `CatalogMaterialRepository`.
- `CatalogSupport.normalizeCategory` trims/uppercases and accepts only `BUILDING_MATERIAL` or `CONSUMABLE` (`IllegalArgumentException` → `400`).
- **Suppliers**: `GET` sorted by `name`; `POST` checks `existsByName` (`409`); `PUT` checks existence (`404`) and duplicate name on rename (`409`); `DELETE` blocks deletion if `catalogMaterialRepository.existsBySupplierId(id)` (`409`).
- **Materials**: `GET` sorted by `displayName`; `POST` checks `existsByMaterialKey` (`409`) and resolves `supplierId` (`404`); `PUT` checks material (`404`), duplicate key (`409`), and supplier (`404`); `DELETE` checks existence (`404`).

### 3.10 `GlobalExceptionHandler` & Security Error Matrix
| Exception / Event | HTTP Status | `ErrorResponse.error` |
| :--- | :--- | :--- |
| Unauthenticated (`AuthenticationEntryPoint`) | `401` | `UNAUTHORIZED` |
| Non-admin on `/api/admin/**` or `/h2-console/**` (`AccessDeniedHandler`) | `403` | `FORBIDDEN` |
| `ProjectNotFoundException`, `CatalogNotFoundException` | `404` | `NOT_FOUND` |
| `CatalogConflictException` | `409` | `CONFLICT` |
| `IllegalArgumentException` | `400` | `BAD_REQUEST` |
| `MethodArgumentNotValidException` | `400` | `VALIDATION_ERROR` |
| `GeminiKeyNotConfiguredException` | `400` | `GEMINI_KEY_NOT_CONFIGURED` |
| `GeminiInvalidKeyException` | `400` | `GEMINI_KEY_INVALID` |
| `GeminiRateLimitException` | `429` | `GEMINI_RATE_LIMITED` |
| `GeminiIntegrationException` | `502` | `GEMINI_API_ERROR` |
| `LocalAiIntegrationException` | `502` | `LOCALAI_API_ERROR` |

---

## 4. Contract Tests (14 Producer + 1 Consumer)

- **Producer (`src/test/resources/contracts/`, verified by `BaseContractTest`)**:
  - `projects/`: `list_projects.yml`, `list_projects_unauthorized.yml`, `create_project.yml`, `get_project_by_id.yml`, `update_project_checklist.yml`
  - `admin/`: `list_suppliers.yml`, `list_suppliers_forbidden.yml`, `list_materials.yml`
  - `gemini/`: `get_gemini_settings.yml`, `save_gemini_settings.yml`, `delete_gemini_settings.yml`, `get_project_visual.yml`, `generate_project_visual.yml`, `delete_project_visual.yml`
- **Token Validation Tests**: `AuthClientTest` covers `common-auth` token introspection and optional legacy fallback behavior. `AuthClientContractTest` exercises the legacy fallback client path (`com.shedplanner:shed-planner-auth:+:stubs:0`).
