# shed-planner-service

Authenticated backend service that stores and generates shed-building projects for **Shed Planner**. Each user can own multiple projects containing:

- Name and description
- Input parameters used to create the plan (key, value, unit)
- Materials list with quantity, unit, estimated cost, and suggested supplier
- Step-by-step build stages
- Stage diagrams (stored as SVG definitions in the base pass)

> On this first pass, `BasePlanGenerator` produces starter materials, stages, and inline SVG diagrams so the end-to-end architecture works cleanly. Detailed engineering calculations can replace it later.

## Features

- Every `/api/**` request requires a valid `Authorization: Bearer <token>` header validated via `POST /api/v1/auth/introspect` against the external [`common-auth`](https://github.com/richard-parry/auth-service) service
- Owner isolation: users can only list and view their own projects
- Persistent H2 database stored on disk at `./data/shed-planner-service-db` (`data/` is in `.gitignore`)
- Spring Cloud Contract **producer** (publishes stubs for `shed-planner-jsf`), with unit tests verifying `common-auth` token introspection

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8082` | HTTP port |
| `SHED_DATA_DIR` | `./data` | Directory holding the H2 database files |
| `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` for H2 console access |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS for the H2 console auth cookie |
| `COMMON_AUTH_URL` | `http://localhost:9000` | Base URL of the external [`common-auth`](https://github.com/richard-parry/auth-service) service |
| `COMMON_AUTH_ENABLED` | `true` | Validate tokens via `common-auth` (`POST /api/v1/auth/introspect`) |
| `SHED_AUTH_FALLBACK_ENABLED` | `false` | Optional legacy auth fallback toggle |
| `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Legacy fallback auth base URL (only used if `COMMON_AUTH_ENABLED=false` or `SHED_AUTH_FALLBACK_ENABLED=true`) |
| `SHED_GEMINI_BASE_URL` | `https://generativelanguage.googleapis.com/v1beta` | Gemini Interactions API base URL |
| `SHED_GEMINI_MODEL` | `gemini-nano-banana-2.1` | Nano Banana image generation model |
| `SHED_GEMINI_API_REVISION` | `2026-05-20` | Gemini Interactions `Api-Revision` header |
| `SHED_GEMINI_ENCRYPTION_SECRET` | dev default | Secret used to derive the AES-256-GCM key for encrypting per-user Gemini API keys (override in production) |
| `SHED_LOCALAI_ENABLED` | `true` | Fall back to LocalAI when a user has not configured a Gemini API key |
| `SHED_LOCALAI_BASE_URL` / `SPRING_AI_OPENAI_BASE_URL` | `http://localhost:8085` | LocalAI OpenAI-compatible base URL (`/v1/images/generations`) |
| `SHED_LOCALAI_MODEL` | `flux.1-dev-ggml` | LocalAI model ID to request |
| `SHED_LOCALAI_API_KEY` / `SPRING_AI_OPENAI_API_KEY` | *(blank)* | Optional Bearer token sent to LocalAI if non-blank |
| `SHED_LOCALAI_CONNECT_TIMEOUT_SECONDS` | `15` | LocalAI HTTP connect timeout |
| `SHED_LOCALAI_READ_TIMEOUT_SECONDS` | `300` | LocalAI HTTP read timeout (sized for local GPU/CPU generation) |

## REST API

All endpoints require `Authorization: Bearer <jwt>`.

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/projects` | List project summaries for the authenticated user |
| `POST` | `/api/projects` | Create a new project and populate its starter build plan |
| `GET` | `/api/projects/{id}` | Retrieve full project details (parameters, materials, stages, diagrams) |
| `GET` | `/api/gemini-settings` | Return masked configuration status for the authenticated user's Gemini API key |
| `PUT` | `/api/gemini-settings` | Encrypt and save the authenticated user's personal Gemini API key |
| `DELETE` | `/api/gemini-settings` | Remove the authenticated user's personal Gemini API key |
| `GET` | `/api/projects/{id}/visual` | Fetch the saved Gemini concept visual for an owned project (`204` if none) |
| `POST` | `/api/projects/{id}/visual` | Generate (or regenerate) a concept visual using the user's Gemini API key, or fall back to LocalAI when no key is configured and `SHED_LOCALAI_ENABLED=true` |
| `DELETE` | `/api/projects/{id}/visual` | Remove the saved concept visual for an owned project |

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

# Run OWASP Dependency-Check
mvn -pl shed-planner-service verify -Powasp
```

## Developer Guide

New to JPA entity relationships, Spring Security filters, `RestClient`, or contract testing? Read [DEV_GUIDE.md](DEV_GUIDE.md).
