# Developer Guide: `shed-planner-auth`

This guide explains how `shed-planner-auth` is structured and how its core technologies fit together. For a class-by-class walkthrough of every endpoint, filter, and service method, see [DETAILED_DEV_GUIDE.md](DETAILED_DEV_GUIDE.md).

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/auth`:

```text
AuthApplication.java
config/       SecurityConfig (stateless filter chain, BCrypt PasswordEncoder)
controller/   AuthController, H2ConsoleAuthController, GlobalExceptionHandler
security/     AdminH2ConsoleFilter (JWT Bearer / HttpOnly cookie auth for /h2-console/**)
service/      AuthService, JwtService, JwtProperties, DuplicateUserException, InvalidCredentialsException
repository/   UserAccountRepository (Spring Data JPA)
domain/       UserAccount entity (users table)
dto/          Immutable request/response Java records
```

ArchUnit (`ArchitectureTest.java`) enforces package layering during `mvn test`:
- `Controller` may not be accessed by any layer and may not depend on `Repository`.
- `Service` may only be accessed by `Controller` and `Security`.
- `Repository` may only be accessed by `Service`.
- `Domain` may only be accessed by `Service` and `Repository`.
- No field injection, no `System.out`/`System.err`, no generic exceptions, and no package cycles.

## 2. Core Technologies Explained

### Spring Boot
Spring Boot starts an embedded Tomcat server (port `8081`) and wires components via constructor **dependency injection**. `@ConfigurationPropertiesScan` on `AuthApplication` binds `shed.jwt.*` into the immutable `JwtProperties` record.

### Spring Data JPA & H2
- **`UserAccount`** (`@Entity`) maps to the `users` table with a UUID primary key, unique `username`, unique `email`, `password_hash`, and `created_at`.
- **`UserAccountRepository`** extends `JpaRepository<UserAccount, UUID>`. Spring Data generates queries from method names (`findByUsername`, `existsByUsername`, `existsByEmail`).
- **H2 persistence**: Controlled by `shed.data-dir` (`SHED_DATA_DIR`). Locally it stores files in `./data/shed-planner-auth-db.mv.db`. In Docker Compose, `SHED_DATA_DIR=/app/data` stores the database inside the `shed-auth-data` named volume. Automated tests switch to an in-memory H2 database (`jdbc:h2:mem:auth-test-db`) via `src/test/resources/application-test.yml`.

### Spring Security, BCrypt & JWT
- **BCrypt (`PasswordEncoder`)**: Passwords are stored as salted one-way BCrypt hashes (`passwordEncoder.encode(...)`) and verified on login with `passwordEncoder.matches(...)`.
- **JWT (JSON Web Token)**: After registration or login, `JwtService` signs a token with HMAC-SHA256 (`shed.jwt.secret`) containing `sub` (username), `uid` (user UUID), `iat`, and `exp` (`shed.jwt.expiration-ms`, default 24h). Downstream services (`shed-planner-service`) call `GET /api/auth/validate` to verify tokens without shared server-side sessions.
- **Stateless CSRF note**: REST API calls authenticate via `Authorization: Bearer <token>`, so CSRF protection is disabled in `SecurityConfig` (documented in `config/spotbugs-exclude.xml`). `X-Frame-Options` is set to `SAMEORIGIN` so the H2 console frames load correctly.

### Admin H2 Database Console Access
The embedded H2 console (`/h2-console`) is locked down to the configured admin username (`shed.admin.username` / `SHED_ADMIN_USERNAME`, default `admin`):
- `POST /h2-console-auth` (`H2ConsoleAuthController`) accepts a form-encoded `token`, validates it, verifies `username` matches `shed.admin.username`, sets the HttpOnly `SHED_H2_TOKEN` cookie scoped to `Path=/h2-console` (`SameSite=Lax`, `Secure=${SHED_H2_COOKIE_SECURE}`), and redirects (`303 See Other`) to `/h2-console`.
- `AdminH2ConsoleFilter` runs on `/h2-console` and `/h2-console/*`, validates the token from either `Authorization: Bearer <token>` or the `SHED_H2_TOKEN` cookie, and grants `ROLE_ADMIN` only when the username matches `shed.admin.username`. Unauthenticated requests receive `401 Unauthorized`; non-admin users receive `403 Forbidden`.
- **Local vs Docker**: `spring.h2.console.settings.web-allow-others` is driven by `SHED_H2_WEB_ALLOW_OTHERS` (default `false` for loopback-only local runs). In `docker-compose.yml`, port `8081` is bound to host loopback (`127.0.0.1:8081:8081`) and `SHED_H2_WEB_ALLOW_OTHERS=true` is set so host browser traffic arriving via the Docker bridge gateway is accepted by H2's `WebServlet`.

### Java `record`s & Lombok
- DTOs (`RegisterRequest`, `LoginRequest`, `AuthResponse`, `TokenValidationResponse`, `ErrorResponse`) and `JwtProperties` use immutable Java `record`s.
- `UserAccount` uses Lombok (`@Getter`, `@Setter`, `@NoArgsConstructor`, `@AllArgsConstructor`, `@Builder`). Root `lombok.config` adds `@Generated` so JaCoCo excludes boilerplate from coverage checks.

## 3. Spring Cloud Contract (Producer Side)

YAML contract files live in `src/test/resources/contracts/auth/`:
- `register_user.yml`
- `login_user.yml`
- `validate_valid_token.yml`
- `validate_invalid_token.yml`

During `mvn install`, `spring-cloud-contract-maven-plugin`:
1. Generates JUnit 5 MockMvc tests extending `BaseContractTest`.
2. Runs them against `AuthController` with `AuthService` mocked for deterministic fixtures.
3. Publishes WireMock stubs (`shed-planner-auth-0.0.1-SNAPSHOT-stubs.jar`) into `~/.m2` so `shed-planner-service` and `shed-planner-jsf` verify their HTTP clients against this contract.

## 4. Testing & Static Analysis Tools

| Tool | What It Checks | Where Configured |
| :--- | :--- | :--- |
| **JUnit 5 + Mockito + MockMvc** | Unit tests (`AuthServiceTest`, `JwtServiceTest`, `AdminH2ConsoleFilterTest`), controller slice tests (`AuthControllerTest`, `H2ConsoleAuthControllerTest`), and H2 integration tests (`AuthControllerIntegrationTest`, `H2ConsoleSecurityIntegrationTest`) | `src/test/java/` |
| **ArchUnit** | Layering, `*Controller`/`*Service` naming, no `@Autowired` field injection, no `System.out`, no generic exceptions, no package cycles | `ArchitectureTest.java` |
| **Spotless** | Google Java Format check/format (runs under `-Pstatic-analysis`, or `mvn spotless:apply`) | Root `pom.xml` |
| **SpotBugs + FindSecBugs** | Bytecode bugs and security findings (runs under `-Pstatic-analysis`) | Root `pom.xml`, `config/spotbugs-exclude.xml` |
| **PMD** | Code smells and best-practice violations (runs under `-Pstatic-analysis`) | Root `pom.xml`, `config/pmd-ruleset.xml` |
| **JaCoCo** | Enforces >= 80% line coverage by default (excluding Lombok `@Generated`) | Root `pom.xml`, `lombok.config` |
| **PITest** | Mutation testing (>= 65% threshold; runs under `-Pstatic-analysis`, skip with `-Dpitest.skip=true`) | Root `pom.xml` |
| **OWASP Dependency-Check** | CVE scanning when run with `-Powasp` (set `NVD_API_KEY`) | Root `pom.xml`, `config/owasp-suppressions.xml` |
