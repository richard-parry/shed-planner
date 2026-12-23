# shed-planner-service

Authenticated backend service that stores and generates shed-building projects for **Shed Planner**. Each user can own multiple projects containing:

- Name and description
- Input parameters used to create the plan (key, value, unit)
- Materials list with quantity, unit, estimated cost, and suggested supplier
- Step-by-step build stages
- Stage diagrams (stored as SVG definitions in the base pass)

> On this first pass, `BasePlanGenerator` produces starter materials, stages, and inline SVG diagrams so the end-to-end architecture works cleanly. Detailed engineering calculations can replace it later.

## Features

- Every `/api/**` request requires a valid `Authorization: Bearer <token>` header validated against `shed-planner-auth`
- Owner isolation: users can only list and view their own projects
- Persistent H2 database stored on disk at `./data/shed-planner-service-db` (`data/` is in `.gitignore`)
- Spring Cloud Contract **consumer** (validates calls to `shed-planner-auth` stubs) and **producer** (publishes stubs for `shed-planner-jsf`)

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8082` | HTTP port |
| `SHED_DATA_DIR` | `./data` | Directory holding the H2 database files |
| `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` for H2 console access |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS for the H2 console auth cookie |
| `SHED_AUTH_BASE_URL` | `http://localhost:8081` | Base URL of `shed-planner-auth` |

## REST API

All endpoints require `Authorization: Bearer <jwt>`.

| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/api/projects` | List project summaries for the authenticated user |
| `POST` | `/api/projects` | Create a new project and populate its starter build plan |
| `GET` | `/api/projects/{id}` | Retrieve full project details (parameters, materials, stages, diagrams) |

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

Ensure `shed-planner-auth` has been installed first (`mvn -pl shed-planner-auth install`) so its contract stubs exist in `~/.m2`.

```bash
# Build, run tests, contracts, and all quality checks
mvn -pl shed-planner-service clean install

# Run the service locally (start shed-planner-auth first)
mvn -pl shed-planner-service spring-boot:run

# Auto-format Java source files
mvn -pl shed-planner-service spotless:apply

# Skip PITest during quick iteration
mvn -pl shed-planner-service verify -Dpitest.skip=true

# Run OWASP Dependency-Check
mvn -pl shed-planner-service verify -Powasp
```

## Developer Guide

New to JPA entity relationships, Spring Security filters, `RestClient`, or contract testing? Read [DEV_GUIDE.md](DEV_GUIDE.md).
