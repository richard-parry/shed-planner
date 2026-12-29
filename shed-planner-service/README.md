# shed-planner-service

Authenticated backend service that designs, calculates, stores, and analyzes shed-building projects for **Shed Planner**. Each user can own multiple projects containing:

- Name, description, and design input parameters (dimensions, base, roof, framing, openings, insulation, finishes, and UK planning site inputs)
- Live design preview (`POST /api/projects/preview`) and in-place editing (`PUT /api/projects/{id}`) with stale AI artifact invalidation
- Engineered materials list (resolved from the seeded UK catalog with quantities, units, estimated costs, and suggested suppliers)
- Cut list, timber stock cutting bars, structural C24 screening checks, UK GPDO Class E planning assessment, interactive DIY checklist, and 3D shed geometry
- Step-by-step build stages with escaped inline SVG diagrams (including elevations, 4 wall-framing elevations, opening details, and a pitch-aware Birdsmouth Notch & Eaves Seat detail)
- Optional dual-provider AI features (Gemini & LocalAI): 4-view concept visualizer, AI Shed Build Coach, Design & Cost-Optimization Audit, Catalog-Grounded Material Substitution Advisor, Personalized Weekend Build Schedule, and Plain-English Planning & Structural Explainer — plus Gemini-grounded Live UK Material Price Check

## Features

- Every `/api/**` request requires a valid `Authorization: Bearer <token>` header validated via `POST /api/v1/auth/introspect` against the external [`common-auth`](https://github.com/richard-parry/auth-service) service
- Owner isolation: users can only list, view, edit, and run AI workflows on their own projects
- Admin-only catalog management (`/api/admin/suppliers`, `/api/admin/materials`) seeded idempotently from `lookups/catalog-defaults.yml` (11 UK suppliers, 76 catalog materials)
- Persistent H2 database stored on disk at `./data/shed-planner-service-db` (`data/` is in `.gitignore`), with `H2SchemaUpgrader` automatically widening legacy `VARCHAR(4000)` text/SVG columns to `VARCHAR(32000)` on startup
- Per-user AES-256-GCM encrypted Gemini API key and **AI Provider Preference** (`AUTO`, `LOCALAI`, or `GEMINI`)
- Spring Cloud Contract **producer** (35 YAML contracts publishing WireMock stubs for `shed-planner-jsf`), plus unit and ArchUnit tests

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8082` | HTTP port |
| `SHED_DATA_DIR` | `./data` | Directory holding the H2 database files |
| `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` for H2 console and catalog admin access |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS for the H2 console auth cookie |
| `SHED_H2_WEB_ALLOW_OTHERS` | `false` | Allow remote H2 console connections (`false` = loopback only) |
| `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL of the external [`common-auth`](https://github.com/richard-parry/auth-service) service |
| `COMMON_AUTH_ENABLED` | `true` | Validate tokens via `common-auth` (`POST /api/v1/auth/introspect`) |
| `SHED_AUTH_FALLBACK_ENABLED` | `false` | Optional legacy auth fallback toggle |
| `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback auth base URL (only used if `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`) |
| `SHED_LOOKUP_UK_SPAN_TABLES` | `classpath:lookups/uk-span-tables.yml` | UK C24 timber span tables & stock lengths |
| `SHED_LOOKUP_QUICKJACK_CONFIG` | `classpath:lookups/quickjack-config.yml` | QuickJack Pro load assumptions & base plate tiers |
| `SHED_LOOKUP_CATALOG_DEFAULTS` | `classpath:lookups/catalog-defaults.yml` | Seeded UK suppliers & catalog materials |
| `SHED_LOOKUP_UK_PLANNING_RULES` | `classpath:lookups/uk-planning-rules.yml` | GPDO 2015 Class E & Building Regs thresholds |
| `SHED_GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Gemini Interactions API base URL |
| `SHED_GEMINI_MODEL` | `gemini-nano-banana-2.1` | Gemini image generation model |
| `SHED_GEMINI_TEXT_MODEL` | `gemini-helium` | Gemini text / structured JSON / Google Search grounding model |
| `SHED_GEMINI_API_REVISION` | `2026-05-20` | Gemini Interactions `Api-Revision` header |
| `SHED_GEMINI_ENCRYPTION_SECRET` | dev default | Secret used to derive the AES-256-GCM key for encrypting per-user Gemini API keys (override in production) |
| `SHED_LOCALAI_ENABLED` | `true` | Enables LocalAI for image and text/JSON dual-provider AI features (governed by each user's `AUTO` / `LOCALAI` / `GEMINI` preference) |
| `SHED_LOCALAI_BASE_URL` / `SPRING_AI_OPENAI_BASE_URL` | `http://localhost:8085` | LocalAI OpenAI-compatible base URL (`/v1/images/generations` and `/v1/chat/completions`) |
| `SHED_LOCALAI_MODEL` | `flux.1-dev-ggml` | LocalAI image model ID |
| `SHED_LOCALAI_TEXT_MODEL` | `gemma-3-4b-it` | LocalAI text / JSON chat completions model ID |
| `SHED_LOCALAI_API_KEY` / `SPRING_AI_OPENAI_API_KEY` | *(blank)* | Optional Bearer token sent to LocalAI if non-blank |
| `SHED_LOCALAI_CONNECT_TIMEOUT_SECONDS` | `15` | LocalAI HTTP connect timeout |
| `SHED_LOCALAI_READ_TIMEOUT_SECONDS` | `300` | LocalAI HTTP read timeout (sized for local GPU/CPU generation) |

## REST API

All `/api/**` endpoints require `Authorization: Bearer <jwt>`. `/api/admin/**` also requires `ROLE_ADMIN`.

### Projects & Engineering Plan
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/projects` | List project summaries for the authenticated user |
| `POST` | `/api/projects/preview` | Compute a transient live preview (elevations, floor framing, 3D geometry, cost, planning, opening validation) |
| `POST` | `/api/projects` | Create a new project and generate its full build plan |
| `GET` | `/api/projects/{id}` | Retrieve full project details (parameters, materials, stages, diagrams, cut list, structural checks, stock cutting bars, 3D geometry, UK planning, checklist) |
| `PUT` | `/api/projects/{id}` | Update an existing project in place, recalculating plan data and invalidating stale AI artifacts |
| `PUT` | `/api/projects/{id}/checklist` | Toggle completion state for a DIY checklist item |

### AI & Gemini Settings
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/gemini-settings` | Return masked Gemini key status, LocalAI model availability, and `aiProviderPreference` |
| `PUT` | `/api/gemini-settings` | Encrypt and save the authenticated user's personal Gemini API key |
| `PUT` | `/api/gemini-settings/provider` | Save the user's AI provider preference (`AUTO`, `LOCALAI`, or `GEMINI`) |
| `DELETE` | `/api/gemini-settings` | Remove the authenticated user's personal Gemini API key |

### Concept Visuals, Price Check, Coach & AI Advisors
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/visual` | Fetch (`204` if none), generate (4 views on Gemini or LocalAI with deterministic seed), or delete concept visuals |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/price-check` | Fetch, run (Gemini + `google_search` grounding in GBP inc. VAT), or delete Live UK Material Price Check |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/coach` | Fetch, ask (Gemini stateful Interactions or LocalAI `/v1/chat/completions`), or clear AI Shed Build Coach session |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/ai/design-audit` | Fetch, run, or delete AI Design & Cost-Optimization Audit |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/ai/substitutions` | Fetch, run, or delete Catalog-Grounded Material Substitution Advisor |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/ai/schedule` | Fetch, run, or delete Personalized Weekend Build Schedule |
| `GET` / `POST` / `DELETE` | `/api/projects/{id}/ai/planning-explainer` | Fetch, run, or delete Plain-English Planning & Structural Explainer (with Neighbour Courtesy Note) |

### Admin Catalog (`ROLE_ADMIN`)
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` / `POST` | `/api/admin/suppliers` | List or create UK suppliers |
| `PUT` / `DELETE` | `/api/admin/suppliers/{id}` | Update or delete a supplier (blocked if materials reference it) |
| `GET` / `POST` | `/api/admin/materials` | List or create catalog materials |
| `PUT` / `DELETE` | `/api/admin/materials/{id}` | Update or delete a catalog material |

### Example: Create a project
```bash
curl -X POST http://localhost:8082/api/projects \
  -H "Authorization: Bearer <jwt>" \
  -H "Content-Type: application/json" \
  -d '{
    "name": "Garden Tool Shed",
    "description": "Compact 2m by 3m timber shed",
    "parameters": [
      {"key": "width", "value": "2.0", "unit": "m"},
      {"key": "length", "value": "3.0", "unit": "m"}
    ]
  }'
```

## Build, Test & Run

```bash
# Build, run tests, contracts, and JaCoCo coverage check
mvn -pl shed-planner-service clean install

# Run static analysis and mutation testing (Spotless, SpotBugs, PMD, PITest)
mvn -pl shed-planner-service verify -Pstatic-analysis

# Run the service locally (start external common-auth from https://github.com/richard-parry/auth-service first)
mvn -pl shed-planner-service spring-boot:run

# Auto-format Java source files
mvn -pl shed-planner-service spotless:apply

# Run static analysis without PITest during quick iteration
mvn -pl shed-planner-service verify -Pstatic-analysis -Dpitest.skip=true

# Verify Javadoc completeness and HTML/doclint (quote -D flags in PowerShell)
mvn -pl shed-planner-service javadoc:javadoc -Dshow=private -DfailOnError=true

# Run OWASP Dependency-Check
mvn -pl shed-planner-service verify -Powasp
```

## Developer Guides

- Overview of architecture, data model, contracts, and quality gates: [DEV_GUIDE.md](DEV_GUIDE.md)
- Complete class-by-class catalog and end-to-end process walkthroughs: [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md)
