# shed-planner-auth

User authentication microservice for the **Shed Planner** application. It handles creating new user accounts, authenticating existing users with BCrypt password hashing, issuing signed JWTs, and validating Bearer tokens for downstream services.

## Features

- User registration (`POST /api/auth/register`) with validation and duplicate username/email protection
- User login (`POST /api/auth/login`) returning a signed JWT token
- Token validation (`GET /api/auth/validate`) used by `shed-planner-service`
- Persistent H2 database stored on disk at `./data/shed-planner-auth-db` (`data/` is in `.gitignore`)
- Stateless Spring Security configuration (no server-side HTTP sessions)
- Spring Cloud Contract producer tests and published WireMock stubs

## Configuration

| Property / Env Var | Default | Description |
| :--- | :--- | :--- |
| `server.port` | `8081` | HTTP port |
| `SHED_DATA_DIR` | `./data` | Directory holding the H2 database files |
| `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` for H2 console access |
| `SHED_H2_COOKIE_SECURE` | `false` | Set `true` behind HTTPS for the H2 console auth cookie |
| `SHED_JWT_SECRET` | Dev base64 key | Base64-encoded HMAC secret (256-bit+); **override in production** |
| `shed.jwt.expiration-ms` | `86400000` (24h) | Token lifetime in milliseconds |

## REST API

### Register a user
```bash
curl -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","email":"alice@example.com","password":"password123"}'
```
Returns `201 Created`:
```json
{"token":"<jwt>","userId":"<uuid>","username":"alice"}
```

### Login
```bash
curl -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"username":"alice","password":"password123"}'
```
Returns `200 OK` with `token`, `userId`, and `username`.

### Validate a token
```bash
curl http://localhost:8081/api/auth/validate \
  -H "Authorization: Bearer <jwt>"
```
Returns `200 OK`:
```json
{"valid":true,"userId":"<uuid>","username":"alice"}
```
Returns `401 Unauthorized` if missing, malformed, or expired.

## Build, Test & Run

From the repository root:

```bash
# Build, run tests, contracts, and JaCoCo coverage check
mvn -pl shed-planner-auth clean install

# Run static analysis and mutation testing (Spotless, SpotBugs, PMD, PITest)
mvn -pl shed-planner-auth verify -Pstatic-analysis

# Run the service locally
mvn -pl shed-planner-auth spring-boot:run

# Auto-format Java source files to Google Java Format
mvn -pl shed-planner-auth spotless:apply

# Run static analysis without PITest during quick iteration
mvn -pl shed-planner-auth verify -Pstatic-analysis -Dpitest.skip=true

# Run OWASP Dependency-Check (recommended with NVD_API_KEY set)
mvn -pl shed-planner-auth verify -Powasp
```

## Developer Guide

New to Spring Boot, JWT, JPA, or the static analysis tools? Read [DEV_GUIDE.md](DEV_GUIDE.md).
