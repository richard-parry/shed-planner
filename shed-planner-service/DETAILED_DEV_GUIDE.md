# Detailed Developer Guide: `shed-planner-service`

This guide documents every production class in `shed-planner-service` (`com.shedplanner.planner`, **195 Java types** across 8 packages) and traces every process end to end at the class and method level. For a high-level overview, see [DEV_GUIDE.md](DEV_GUIDE.md).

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
| `shed.lookups.catalog-defaults` | `SHED_LOOKUP_CATALOG_DEFAULTS` | `classpath:lookups/catalog-defaults.yml` | Seeded suppliers (11) & catalog materials (76) |
| `shed.lookups.uk-planning-rules` | `SHED_LOOKUP_UK_PLANNING_RULES` | `classpath:lookups/uk-planning-rules.yml` | GPDO 2015 Class E & Building Regs thresholds |
| `shed.gemini.base-url` | `SHED_GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Gemini Interactions API base URL |
| `shed.gemini.model` | `SHED_GEMINI_MODEL` | `gemini-nano-banana-2.1` | Image generation model |
| `shed.gemini.text-model` | `SHED_GEMINI_TEXT_MODEL` | `gemini-helium` | Text, structured JSON, coach, and Google Search grounding model |
| `shed.gemini.api-revision` | `SHED_GEMINI_API_REVISION` | `2026-05-20` | `Api-Revision` HTTP header |
| `shed.gemini.encryption-secret` | `SHED_GEMINI_ENCRYPTION_SECRET` | Base64 dev secret | Seed string hashed via SHA-256 to derive AES-256-GCM key |
| `shed.gemini.connect-timeout-seconds` / `read-timeout-seconds` | — | `15` / `120` | HTTP timeouts for Gemini |
| `shed.localai.enabled` | `SHED_LOCALAI_ENABLED` | `true` | Enables LocalAI for image and text/JSON dual-provider AI features (governed by user preference `AUTO`/`LOCALAI`/`GEMINI`) |
| `shed.localai.base-url` | `SHED_LOCALAI_BASE_URL` / `SPRING_AI_OPENAI_BASE_URL` | `http://localhost:8085` | LocalAI OpenAI-compatible base URL |
| `shed.localai.model` | `SHED_LOCALAI_MODEL` | `flux.1-dev-ggml` | Model ID sent to `/v1/images/generations` |
| `shed.localai.text-model` | `SHED_LOCALAI_TEXT_MODEL` | `gemma-3-4b-it` | Model ID sent to `/v1/chat/completions` |
| `shed.localai.api-key` | `SHED_LOCALAI_API_KEY` / `SPRING_AI_OPENAI_API_KEY` | `""` | Optional Bearer token sent to LocalAI |
| `shed.localai.connect-timeout-seconds` / `read-timeout-seconds` | `SHED_LOCALAI_CONNECT_TIMEOUT_SECONDS` / `SHED_LOCALAI_READ_TIMEOUT_SECONDS` | `15` / `300` | HTTP timeouts for LocalAI |

---

## 2. Complete Class Catalog (195 Types)

### `com.shedplanner.planner` (1)
- `ShedPlannerServiceApplication` (`@SpringBootApplication`, `@EnableConfigurationProperties({AuthServiceProperties, GeminiProperties, LocalAiProperties, LookupProperties})`)

### `com.shedplanner.planner.config` (8)
- `AuthServiceProperties` (record) — `baseUrl`, `commonBaseUrl`, `commonEnabled`, `fallbackEnabled` (`effectiveCommonBaseUrl()`)
- `GeminiProperties` (record) — `baseUrl`, `model`, `textModel`, `apiRevision`, `encryptionSecret`, `connectTimeoutSeconds`, `readTimeoutSeconds`
- `LocalAiProperties` (record) — `enabled`, `baseUrl`, `model`, `textModel`, `apiKey`, `connectTimeoutSeconds`, `readTimeoutSeconds`
- `LookupProperties` (record) — 4 YAML path fields + `resolve*()` helpers
- `H2SchemaUpgrader` (`@Component`, `ApplicationRunner`) — automatically widens legacy H2 `VARCHAR(4000)` text/SVG columns to `VARCHAR(32000)` on startup
- `RestClientConfig` (`@Configuration`) — exposes qualified `RestClient` beans: `commonAuthRestClient` (`2s` connect / `3s` read), `authRestClient` (legacy fallback), `geminiRestClient`, `localAiRestClient`
- `SecurityConfig` (`@Configuration`, `@EnableWebSecurity`) — stateless JWT filter chain, `SAMEORIGIN` framing, JSON `401`/`403` handlers, RBAC rules
- `YamlLookupLoader` (final utility) — `loadClasspath(path, Class<T>)`, `load(Resource, Class<T>)` using `YamlMapFactoryBean` + Jackson `ObjectMapper.convertValue`

### `com.shedplanner.planner.security` (3)
- `AuthenticatedUser` (record) — `(String userId, String username)`
- `AuthClient` (`@Component`) — `validateBearerToken(String)` calls `POST /api/v1/auth/introspect` on `common-auth` (with optional legacy fallback to `GET /api/auth/validate`)
- `AuthTokenFilter` (`@Component`, extends `OncePerRequestFilter`) — reads `Authorization: Bearer` (or `SHED_H2_TOKEN` cookie on `/h2-console/**`), validates via `AuthClient`, grants `ROLE_USER` + conditional `ROLE_ADMIN`

### `com.shedplanner.planner.controller` (9)
- `ProjectController` (`/api/projects`) — `GET /`, `POST /preview`, `POST /`, `GET /{id}`, `PUT /{id}`, `PUT /{id}/checklist`
- `ProjectVisualController` (`/api/projects/{id}/visual`) — `GET /`, `POST /`, `DELETE /`
- `ProjectPriceCheckController` (`/api/projects/{id}/price-check`) — `GET /`, `POST /`, `DELETE /`
- `ProjectCoachController` (`/api/projects/{id}/coach`) — `GET /`, `POST /`, `DELETE /`
- `ProjectAiAdvisorController` (`/api/projects/{id}/ai`) — `GET/POST/DELETE` for `/design-audit`, `/substitutions`, `/schedule`, and `/planning-explainer`
- `GeminiSettingsController` (`/api/gemini-settings`) — `GET /`, `PUT /`, `PUT /provider`, `DELETE /`
- `AdminCatalogController` (`/api/admin`) — suppliers CRUD (`/suppliers`, `/suppliers/{id}`) & materials CRUD (`/materials`, `/materials/{id}`)
- `H2ConsoleAuthController` — `POST /h2-console-auth` (`303 See Other` + `SHED_H2_TOKEN` cookie)
- `GlobalExceptionHandler` (`@RestControllerAdvice`) — maps domain, validation, Gemini, and LocalAI exceptions to `ErrorResponse`

### `com.shedplanner.planner.domain` (15 JPA `@Entity` Classes)
| Entity | Table | Primary Key | Relationships & Notes |
| :--- | :--- | :--- | :--- |
| `ShedProject` | `shed_projects` | `UUID id` | `owner_id`, `name(120)`, `description(1000)`, timestamps, `front_view_svg(32000)`, `side_view_svg(32000)`; `@OneToMany` cascade ALL + orphanRemoval: `parameters`, `materials`, `stages` (`@OrderBy("stageOrder ASC")`) |
| `ProjectParameter` | `project_parameters` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `param_key(80)`, `param_value(200)`, `unit(40)` |
| `MaterialItem` | `material_items` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `name(150)`, `quantity(10,2)`, `unit(40)`, `estimated_cost(12,2)`, `suggested_supplier(150)` |
| `BuildStage` | `build_stages` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `stage_order`, `title(150)`, `instructions(32000)`; `@OneToMany`: `materials`, `diagrams` |
| `StageMaterial` | `stage_materials` | `UUID id` | `@ManyToOne(LAZY)` `stage_id`, `name(150)`, `quantity(10,2)`, `unit(40)` |
| `StageDiagram` | `stage_diagrams` | `UUID id` | `@ManyToOne(LAZY)` `stage_id`, `title(150)`, `format(40)`, `content_ref(32000)` |
| `ProjectChecklistState` | `project_checklist_states` | `UUID id` | Unique `(project_id, item_key)`; `owner_id(64)`, `item_key(80)`, `updated_at` |
| `ProjectVisual` | `project_visuals` | `UUID projectId` (assigned) | `owner_id(64)`, `mime_type(64)`, `@Lob image_base64`, `setting_note(300)`, `aspect_ratio(16)`, `model_name(64)`, `prompt_used(2000)`, `generated_at`; `@OneToMany` `views` (`@OrderBy("viewOrder ASC")`) |
| `ProjectVisualImage` | `project_visual_images` | `UUID id` | `@ManyToOne(LAZY)` `project_id`, `view_order`, `view_key(64)`, `view_label(120)`, `view_category(32)`, `mime_type(64)`, `@Lob image_base64`, `prompt_used(2000)` |
| `ProjectPriceCheck` | `project_price_checks` | `UUID projectId` (assigned) | `owner_id(64)`, `region(100)`, `model_name(64)`, `summary(2000)`, `static_total_gbp`, `live_total_gbp`, `difference_gbp`, `@Lob items_json`, `@Lob sources_json`, `@Lob search_queries_json`, `checked_at` |
| `ProjectCoachSession` | `project_coach_sessions` | `UUID projectId` (assigned) | `owner_id(64)`, `model_name(64)`, `last_interaction_id(255)`, `@Lob messages_json`, `updated_at` |
| `ProjectAiReport` | `project_ai_reports` | `UUID id` | Unique `(project_id, owner_id, report_type)`; `report_type(48)` (`DESIGN_AUDIT`, `MATERIAL_SUBSTITUTIONS`, `WEEKEND_SCHEDULE`, `PLANNING_EXPLAINER`), `provider_name(32)`, `model_name(96)`, `@Lob payload_json`, `generated_at` |
| `UserGeminiSetting` | `user_gemini_settings` | `String ownerId` (assigned) | `encrypted_api_key(1024)`, `masked_api_key(32)`, nullable `ai_provider_preference(32)` (`AUTO`/`LOCALAI`/`GEMINI`), `updated_at` |
| `Supplier` | `suppliers` | `UUID id` | `name(150, unique)`, `category(40)`, `website(255)`, `notes(500)` |
| `CatalogMaterial` | `catalog_materials` | `UUID id` | `material_key(80, unique)`, `display_name(150)`, `category(40)`, `unit(40)`, `unit_cost(12,2)`, `@ManyToOne(EAGER, optional=false)` `supplier_id` |

### `com.shedplanner.planner.repository` (9 Interfaces)
- `ShedProjectRepository` — `findByOwnerIdOrderByCreatedAtDesc(String)`, `findByIdAndOwnerId(UUID, String)`
- `ProjectChecklistStateRepository` — `findByProjectIdAndOwnerId`, `findByProjectIdAndOwnerIdAndItemKey`, `deleteByProjectIdAndOwnerIdAndItemKey`
- `ProjectVisualRepository` — `findByProjectIdAndOwnerId(UUID, String)`
- `ProjectPriceCheckRepository` — `findByProjectIdAndOwnerId(UUID, String)`
- `ProjectCoachSessionRepository` — `findByProjectIdAndOwnerId(UUID, String)`
- `ProjectAiReportRepository` — `findByProjectIdAndOwnerIdAndReportType`, `deleteByProjectIdAndOwnerId`, `deleteByProjectIdAndOwnerIdAndReportType`
- `UserGeminiSettingRepository` — standard `JpaRepository<UserGeminiSetting, String>`
- `SupplierRepository` — `findAllByOrderByNameAsc()`, `existsByName`, `findByName`
- `CatalogMaterialRepository` — `findAllByOrderByDisplayNameAsc()`, `findByMaterialKey`, `existsByMaterialKey`, `existsBySupplierId`

### `com.shedplanner.planner.dto` (52 Records)
- **Projects, Preview & Editing (15)**: `CreateProjectRequest`, `ProjectParameterDto`, `ProjectSummaryDto`, `ProjectDetailDto`, `ProjectPreviewRequest`, `ProjectPreviewDto`, `PreviewCostCategoryDto`, `PreviewPlanningStatusDto`, `MaterialItemDto`, `BuildStageDto`, `StageMaterialDto`, `StageDiagramDto`, `CutListItemDto`, `StockCuttingBarDto`, `StockCutSegmentDto`
- **3D Geometry, Openings & Engineering (5)**: `Shed3dGeometryDto`, `ShedOpeningDto`, `OpeningValidationIssueDto`, `StructuralCheckDto`, `ErrorResponse`
- **UK Planning & Checklist (5)**: `UkPlanningAssessmentDto`, `PlanningRuleCheckDto`, `DiyChecklistDto`, `ChecklistItemDto`, `UpdateChecklistItemRequest`
- **AI Settings & Concept Visuals (6)**: `GeminiKeyStatusDto` (7 fields), `SaveGeminiKeyRequest`, `UpdateAiProviderRequest`, `GenerateVisualRequest`, `ProjectVisualDto`, `ProjectVisualViewDto`
- **Live UK Material Price Check (4)**: `CheckPricesRequest`, `ProjectPriceCheckDto`, `MaterialPriceComparisonDto`, `PriceCitationDto`
- **AI Shed Build Coach (3)**: `CoachQuestionRequest`, `ProjectCoachConversationDto`, `CoachMessageDto`
- **Dual-Provider AI Advisors (10)**: `DesignAuditReportDto`, `DesignAuditFindingDto`, `MaterialSubstitutionRequest`, `MaterialSubstitutionReportDto`, `MaterialSubstitutionOptionDto`, `WeekendScheduleRequest`, `WeekendScheduleReportDto`, `BuildScheduleSessionDto`, `PlanningExplainerRequest`, `PlanningExplainerReportDto`
- **Admin Catalog (4)**: `SupplierDto`, `SaveSupplierRequest`, `CatalogMaterialDto`, `SaveCatalogMaterialRequest`

### `com.shedplanner.planner.service` (98 Types)
- **Spring Beans (20)**: `LookupStartupLoader`, `CatalogDataSeeder`, `CatalogService`, `ProjectService`, `ProjectMapper`, `BasePlanGenerator`, `ApiKeyCryptoService`, `GeminiSettingsService`, `GeminiInteractionsClient`, `GeminiImageService`, `GeminiPriceCheckService`, `GeminiCoachService`, `GeminiTextService`, `LocalAiImageService`, `LocalAiTextService`, `AiTextRouterService`, `ProjectVisualService`, `ProjectPriceCheckService`, `ProjectCoachService`, `ProjectAiAdvisorService`.
- **Engineering, Geometry, Diagram & Planning Calculators/Builders (37)**: `CatalogSupport`, `ShedPlanCalculator`, `WallPlanCalculator`, `RoofPlanCalculator`, `QuickJackPlanCalculator`, `UkSpanTables`, `SheetMaterialCalculator`, `TimberStockOptimizer`, `StockRunSplitter`, `CutListCalculator`, `StockCuttingBarBuilder`, `MaterialCategoryClassifier`, `PlanMaterialResolver`, `ProjectPreviewBuilder`, `ProjectUpdateSupport`, `OpeningLayoutEngine`, `OpeningValidator`, `OpeningsCutListSupport`, `OpeningsDiagramBuilder`, `UpvcOpeningInstructionSupport`, `UpvcOpeningsDiagramSupport`, `ElevationOpeningSvgRenderer`, `InsulationPlanSupport`, `RoofFinishPlanSupport`, `RoofInstructionBuilder`, `RoofTrussDiagramBuilder`, `WallInstructionBuilder`, `StageInstructionBuilder`, `ShedDiagramBuilder`, `ShedElevationSvgBuilder`, `Shed3dGeometryBuilder`, `SvgBlueprintPrimitives`, `UnitFormatSupport`, `WallWindowLayout`, `UkPlanningPermissionEvaluator`, `StructuralScreeningEvaluator`, `DiyChecklistBuilder`.
- **AI Abstraction, Prompt, Codec & Parse Helpers (14)**: `AiProviderType`, `AiTextProvider`, `AiJsonParseSupport`, `ProjectVisualSupport`, `ShedVisualPromptBuilder`, `PriceCheckPromptSupport`, `PriceCheckResponseParser`, `PriceCheckComparisonMapper`, `CoachPromptSupport`, `CoachMessageCodec`, `DesignAuditPromptSupport`, `MaterialSubstitutionPromptSupport`, `WeekendSchedulePromptSupport`, `PlanningExplainerPromptSupport`.
- **Value Records & Enums (18)**: `ShedParameters`, `ShedEnvelopeSpec`, `ShedFinishSpec`, `ShedInsulationSpec`, `ShedOpening`, `ShedOpeningsConfig`, `ShedDoorType`, `ShedWindowType`, `ShedCalculationResult`, `GeneratedImage`, `UkPlanningInputs`, `CatalogDefaultsData`, `QuickJackLookupData`, `UkSpanTableData`, `UkPlanningRulesData`, `WallFrameSpec`, `WallFace`, `ElevationSlope`.
- **Exceptions (9)**: `ProjectNotFoundException`, `CatalogNotFoundException`, `CatalogConflictException`, `GeminiKeyNotConfiguredException`, `GeminiInvalidKeyException`, `GeminiRateLimitException`, `GeminiIntegrationException`, `GeminiInteractionExpiredException`, `LocalAiIntegrationException`.

---

## 3. Process-by-Process Class-Level Walkthroughs

### 3.1 Startup Lookup Loading, Schema Upgrade & Idempotent Catalog Seeding
1. **`H2SchemaUpgrader`** (`ApplicationRunner`) runs on startup when connected to H2 (`DatabaseMetaData.getDatabaseProductName()` contains `"H2"`). Using a fixed whitelisted `switch`, it widens legacy `VARCHAR(4000)` columns (`BUILD_STAGES.INSTRUCTIONS`, `STAGE_DIAGRAMS.CONTENT_REF`, `SHED_PROJECTS.FRONT_VIEW_SVG`, `SHED_PROJECTS.SIDE_VIEW_SVG`) to `VARCHAR(32000)`.
2. **Static fallback defaults**: `UkSpanTables.DATA`, `QuickJackPlanCalculator.DATA`, `CatalogDataSeeder.CATALOG_DEFAULTS`, and `UkPlanningPermissionEvaluator.RULES` each initialize an `AtomicReference` via `YamlLookupLoader.loadClasspath(...)` so pure unit tests work without a Spring context.
3. **`LookupStartupLoader`** resolves the 4 YAML paths from `LookupProperties` via `ResourceLoader` and updates each `AtomicReference`:
   - `uk-span-tables.yml` → `UkSpanTableData` (wall studs 2x2/2x3/2x4, floor joists, flat-roof joists, pitched rafters, stud spacing limits, stock lengths `[2.4, 3.0, 3.6, 4.2, 4.8]m`).
   - `quickjack-config.yml` → `QuickJackLookupData` (dead/live/snow kg/m² assumptions + 4 base plate tiers: 6"/150mm 275kg, 8"/200mm 500kg, 10"/250mm 750kg, 12"/300mm 1000kg).
   - `catalog-defaults.yml` → `CatalogDefaultsData` (**11 UK suppliers**, **76 catalog materials**).
   - `uk-planning-rules.yml` → `UkPlanningRulesData` (GPDO 2015 Class E limits + Building Regs 15/30 m² + advisory notes).
4. **`CatalogDataSeeder.run`** (`ApplicationRunner`, `@Transactional`): idempotently seeds default suppliers and materials without overwriting admin modifications.

### 3.2 Request Authentication, Owner Isolation & Admin RBAC
1. `SecurityConfig.securityFilterChain` disables CSRF, sets `X-Frame-Options: SAMEORIGIN`, sets `SessionCreationPolicy.STATELESS`, permits `/actuator/health` and `/h2-console-auth`, enforces `hasRole("ADMIN")` on `/h2-console/**` and `/api/admin/**`, requires authentication for `/api/**`, and installs `AuthTokenFilter`.
2. `AuthTokenFilter.doFilterInternal` extracts `Authorization: Bearer <token>` (or `SHED_H2_TOKEN` cookie on `/h2-console` and `/h2-console/*`), calls `AuthClient.validateBearerToken(token)` → `POST {shed.auth.common-base-url}/api/v1/auth/introspect` on external [`common-auth`](https://github.com/richard-parry/auth-service) (falling back to legacy `GET {shed.auth.base-url}/api/auth/validate` only when enabled), and sets `SecurityContextHolder` with `AuthenticatedUser(userId, username)` and `ROLE_USER` (+ `ROLE_ADMIN` if `username.equals(shed.admin.username)`).
3. `H2ConsoleAuthController` (`POST /h2-console-auth`) validates the form-encoded `token` via `AuthClient`, returns `401` (invalid) or `403` (non-admin), otherwise sets HttpOnly `SHED_H2_TOKEN` (`Path=/h2-console`, `SameSite=Lax`, `Secure=${shed.h2.cookie-secure}`) and responds `303 See Other` → `/h2-console`.

### 3.3 Create Project (`POST /api/projects`), Live Preview (`POST /api/projects/preview`) & Update Project (`PUT /api/projects/{id}`)
- **Create Project**:
  - `ProjectController.createProject` → `ProjectService.createProject(ownerId, request)` (`@Transactional`).
  - Applies and validates parameters via `ProjectUpdateSupport.applyParameters` and `ProjectUpdateSupport.validateManualOpenings`.
  - `BasePlanGenerator.populateStarterPlan(project)` runs `ShedPlanCalculator.calculate(params)` (including `ShedEnvelopeSpec`, `ShedFinishSpec`, `ShedInsulationSpec`, `ShedOpeningsConfig`, `OpeningLayoutEngine`, `OpeningValidator`, `WallPlanCalculator`, `RoofPlanCalculator`, `QuickJackPlanCalculator`, `SheetMaterialCalculator`, `TimberStockOptimizer`, `StockRunSplitter`, `InsulationPlanSupport`, and `RoofFinishPlanSupport`).
  - Generates inline SVG diagrams (`ShedElevationSvgBuilder`, `ElevationOpeningSvgRenderer`, `ShedDiagramBuilder`, `OpeningsDiagramBuilder`, `UpvcOpeningsDiagramSupport`, `RoofTrussDiagramBuilder`) and stage instructions (`StageInstructionBuilder`, `WallInstructionBuilder`, `RoofInstructionBuilder`, `UpvcOpeningInstructionSupport`).
  - **Birdsmouth Notch & Eaves Seat Detail SVG (`RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg`)**: Computes a pitch-aware 7-vertex notched rafter polygon dynamically in `viewBox='0 0 280 174'` anchored at the top-plate outer corner, with an internal dashed 1/3-depth guide line and non-overlapping cut/angle labels.
  - Saves `ShedProject` (cascading all children) and returns `ProjectMapper.toDetail(saved, Set.of())`.
- **Live Preview (`POST /api/projects/preview`)**:
  - `ProjectService.previewProject` (`readOnly = true`) delegates to `ProjectPreviewBuilder.buildPreview(basePlanGenerator, request)`.
  - Returns transient `ProjectPreviewDto` containing front/side/floor SVGs, footprint/heights/pitch, cost breakdown (`MaterialCategoryClassifier`), planning status badge, `Shed3dGeometryDto` (`Shed3dGeometryBuilder`), and `openingValidationIssues`.
- **Update Project (`PUT /api/projects/{id}`)**:
  - `ProjectService.updateProject` snapshots previous `ShedParameters`, replaces parameters/materials/stages/SVGs in place, validates manual openings, and preserves project ID, ownership, creation timestamp, and compatible checklist ticks (removing obsolete `ProjectChecklistState` rows via `ProjectUpdateSupport.findObsoleteChecklistStates`).
  - **Stale Cached AI Artifact Invalidation**:
    - If physical design parameters changed (`ProjectUpdateSupport.designParametersChanged`), deletes cached `ProjectVisual`, `ProjectPriceCheck`, and **all** `ProjectAiReport` rows for the project.
    - If only metadata (name/description) or UK planning site fields changed, preserves visuals and price checks and deletes **only** `PLANNING_EXPLAINER`.

### 3.4 List Projects for a User (`GET /api/projects`)
- `ProjectController.listProjects` → `ProjectService.listProjectsForUser(ownerId)` (`readOnly = true`).
- Queries `findByOwnerIdOrderByCreatedAtDesc(ownerId)` and maps each entity via `ProjectMapper.toSummary`, regenerating SVGs only if a legacy row has null/blank stored SVGs.

### 3.5 Get Project Detail (`GET /api/projects/{id}`)
- `ProjectController.getProject` → `ProjectService.getProjectForUser(id, ownerId)` (`readOnly = true`).
- Verifies ownership (`404` otherwise), loads completed checklist keys, and maps via `ProjectMapper.toDetail(project, completedKeys)`, dynamically computing:
  - `cutList` (`CutListCalculator` + `OpeningsCutListSupport`)
  - `ukPlanningAssessment` (`UkPlanningInputs` + `UkPlanningPermissionEvaluator`)
  - `diyChecklist` (`DiyChecklistBuilder`)
  - `structuralChecks` (`StructuralScreeningEvaluator`)
  - `stockCuttingBars` (`StockCuttingBarBuilder`)
  - `geometry3d` (`Shed3dGeometryBuilder`)

### 3.6 Update DIY Checklist (`PUT /api/projects/{id}/checklist`)
- `ProjectController.updateChecklistItem` → `ProjectService.updateChecklistItem`.
- Validates ownership (`404` otherwise), upserts or deletes `ProjectChecklistState(projectId, ownerId, itemKey, updatedAt)`, and returns refreshed `DiyChecklistDto`.

### 3.7 Multi-Angle Concept Visuals — Dual-Provider Gemini & LocalAI (`GET/POST/DELETE /api/projects/{id}/visual`)
- `ProjectVisualController` → `ProjectVisualService.generateVisualForUser(projectId, ownerId, request)`:
  - Resolves provider via `geminiSettingsService.resolveProvider(ownerId, "Concept Visualization")` (honoring `AUTO`, `LOCALAI`, `GEMINI`).
  - **Gemini branch (`ProjectVisualSupport.generateGeminiViews`)**: Generates **4 views** sequentially (`exterior_front_angle` hero + reference-grounded `exterior_rear_side`, `interior_from_door`, `interior_toward_door`) via `GeminiImageService` (`POST {baseUrl}/interactions`). Gemini runtime errors propagate directly (no silent fallback).
  - **LocalAI branch (`ProjectVisualSupport.generateLocalAiViews`)**: Generates **all 4 views** using self-contained prompts (`withReferenceImage = false`) and a deterministic project-derived `seed` (`project.getId().getMostSignificantBits() & 0x7FFFFFFFL`) via `LocalAiImageService.generateImage(prompt, aspectRatio, seed)` (`POST {baseUrl}/v1/images/generations`).
  - Upserts `ProjectVisual` (PK `projectId`) with hero metadata and replaces child `ProjectVisualImage` rows.
- `GET` returns `200 ProjectVisualDto` or `204 No Content`. `DELETE` removes the visual and child views (`204 No Content`).

### 3.8 AI & Gemini Settings (`GET/PUT/PUT /provider/DELETE /api/gemini-settings`)
- `GeminiSettingsController` → `GeminiSettingsService` → `UserGeminiSettingRepository` + `ApiKeyCryptoService` + `LocalAiProperties`.
- `ApiKeyCryptoService` derives a 256-bit AES key via `SHA-256(secret UTF-8)` and encrypts with `AES/GCM/NoPadding` (12-byte random IV, 128-bit tag).
- `GET` returns the 7-field `GeminiKeyStatusDto(configured, maskedKey, updatedAt, localAiFallbackEnabled, localAiModel, localAiTextModel, aiProviderPreference)`.
- `PUT /api/gemini-settings` encrypts and saves the user's Gemini API key while preserving their provider preference.
- `PUT /api/gemini-settings/provider` validates `UpdateAiProviderRequest` (`AUTO`, `LOCALAI`, or `GEMINI`) via `AiProviderType.validatePreference` and persists `ai_provider_preference`.
- `GeminiSettingsService.resolveProvider(ownerId, featureName)` implements provider routing:
  - `AUTO`: Gemini if a key is saved, else LocalAI if enabled, else `GeminiKeyNotConfiguredException`.
  - `GEMINI`: requires saved Gemini key (never falls back to LocalAI).
  - `LOCALAI`: forces LocalAI if enabled, else `LocalAiIntegrationException`.
- `DELETE` deletes `UserGeminiSetting` (`204 No Content`).

### 3.9 Shared Dual-Provider AI Text Layer
- `AiTextProvider` defines `AiChatMessage(role, content)`, `AiTextRequest(apiKey, systemInstruction, history, userPrompt, jsonSchema, featureLabel)`, and `AiTextResponse(text, modelName)`.
- `GeminiInteractionsClient` centralizes `POST /v1beta/interactions` calls, `x-goog-api-key`/`Api-Revision` headers, and HTTP error mapping.
- `GeminiTextService` implements `AiTextProvider` using `shed.gemini.text-model` (`gemini-helium`) with optional JSON schema `response_format`.
- `LocalAiTextService` implements `AiTextProvider` using OpenAI-compatible `POST {baseUrl}/v1/chat/completions` with `shed.localai.text-model` (`gemma-3-4b-it`), passing `response_format: {"type":"json_object"}` when a JSON schema is requested.
- `AiTextRouterService` resolves the user's provider via `GeminiSettingsService.resolveProvider`, routes to Gemini or LocalAI, and parses JSON payloads through `AiJsonParseSupport` (which tolerates Markdown fences and leading/trailing prose).

### 3.10 Live UK Material Price Check (`GET/POST/DELETE /api/projects/{id}/price-check`)
- `ProjectPriceCheckController` → `ProjectPriceCheckService` → `GeminiPriceCheckService` (`GeminiInteractionsClient`).
- Always requires a saved Gemini API key (`requireDecryptedApiKey`) because it uses Gemini **`google_search` grounding** with structured JSON output (`PriceCheckPromptSupport`, `PriceCheckResponseParser`, `PriceCheckComparisonMapper`).
- Persists summary, GBP totals (inc. VAT), per-material comparisons, citations, and executed search queries in `ProjectPriceCheck` (`project_price_checks`).

### 3.11 AI Shed Build Coach (`GET/POST/DELETE /api/projects/{id}/coach`)
- `ProjectCoachController` → `ProjectCoachService`.
- Resolves provider via `geminiSettingsService.resolveProvider(ownerId, "AI Shed Build Coach")`:
  - **Gemini**: Calls `GeminiCoachService` with `lastInteractionId` (`previous_interaction_id`). On `GeminiInteractionExpiredException`, transparently rebuilds recent history via `CoachPromptSupport.buildFallbackPromptWithHistory` and retries with `null` interaction ID.
  - **LocalAI**: Calls `LocalAiTextService` with up to `MAX_LOCALAI_HISTORY` (8) persisted messages mapped to `user`/`assistant` roles (`lastInteractionId = null`).
- Appends and trims conversation messages via `CoachMessageCodec` and persists in `ProjectCoachSession` (`project_coach_sessions`).

### 3.12 Four Dual-Provider AI Advisors (`GET/POST/DELETE /api/projects/{id}/ai/*`)
- `ProjectAiAdvisorController` → `ProjectAiAdvisorService` → `AiTextRouterService` → `ProjectAiReportRepository` (`project_ai_reports`, unique `(project_id, owner_id, report_type)`).
- Supported report endpoints:
  - `/design-audit` (`DESIGN_AUDIT`, `DesignAuditPromptSupport`) — audits cut-list waste, structural checks, GPDO planning status, and cost drivers.
  - `/substitutions` (`MATERIAL_SUBSTITUTIONS`, `MaterialSubstitutionPromptSupport`) — grounds suggestions strictly in the Shed Planner catalog loaded from `CatalogService` with approximate GBP cost deltas (100% offline-capable on LocalAI).
  - `/schedule` (`WEEKEND_SCHEDULE`, `WeekendSchedulePromptSupport`) — builds a weekend-by-weekend plan tailored to crew size, skill level, daily hours, and tools, highlighting weather-sensitive tasks and two-person lifts.
  - `/planning-explainer` (`PLANNING_EXPLAINER`, `PlanningExplainerPromptSupport`) — explains Class E planning and C24 span checks in plain English and drafts a copyable neighbour courtesy note.

### 3.13 Admin Catalog CRUD (`/api/admin/suppliers`, `/api/admin/materials`)
- Protected by `hasRole("ADMIN")` in `SecurityConfig`.
- `AdminCatalogController` → `CatalogService` → `CatalogSupport`, `SupplierRepository`, `CatalogMaterialRepository`.
- `CatalogSupport.normalizeCategory` accepts only `BUILDING_MATERIAL` or `CONSUMABLE` (`400` otherwise).
- Suppliers enforce unique names (`409`) and block deletion if referenced by any material (`409`). Materials enforce unique `materialKey` (`409`) and valid `supplierId` (`404`).

### 3.14 `GlobalExceptionHandler` & Security Error Matrix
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

## 4. Contract Tests, Static Analysis & Javadoc Standards

- **Producer Contracts (35 YAML files in `src/test/resources/contracts/`, verified by `BaseContractTest`)**:
  - `projects/` (7): `list_projects.yml`, `list_projects_unauthorized.yml`, `preview_project.yml`, `create_project.yml`, `get_project_by_id.yml`, `update_project.yml`, `update_project_checklist.yml`
  - `admin/` (3): `list_suppliers.yml`, `list_suppliers_forbidden.yml`, `list_materials.yml`
  - `gemini/` (25):
    - Settings (4): `get_gemini_settings.yml`, `save_gemini_settings.yml`, `update_ai_provider.yml`, `delete_gemini_settings.yml`
    - Visuals (3): `get_project_visual.yml`, `generate_project_visual.yml`, `delete_project_visual.yml`
    - Price Check (3): `get_project_price_check.yml`, `run_project_price_check.yml`, `delete_project_price_check.yml`
    - Build Coach (3): `get_project_coach.yml`, `ask_project_coach.yml`, `delete_project_coach.yml`
    - AI Advisors (12): `get_/run_/delete_design_audit.yml`, `get_/run_/delete_material_substitutions.yml`, `get_/run_/delete_weekend_schedule.yml`, `get_/run_/delete_planning_explainer.yml`
- **Token Validation Tests**: `AuthClientTest` covers `common-auth` introspection and optional fallback behavior; `AuthClientContractTest` exercises the legacy fallback client path.
- **Static Analysis & Javadocs**:
  - SpotBugs exclusions for intentional Spring bean DI references live in `config/spotbugs-exclude.xml`.
  - All non-trivial Java methods include Javadocs describing use and implementation. Verify with `mvn -pl shed-planner-service javadoc:javadoc -Dshow=private -DfailOnError=true` (quote `-D...` flags in PowerShell).
