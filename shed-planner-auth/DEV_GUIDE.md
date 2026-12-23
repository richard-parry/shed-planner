# Developer Guide: `shed-planner-auth`

This guide explains how `shed-planner-auth` works, assuming little or no prior experience with Spring Boot, Spring Security, JWTs, JPA/H2, or the quality tools configured in Maven.

## 1. How the Module Is Organized

Code lives under `src/main/java/com/shedplanner/auth`:

```text
controller/   HTTP endpoints (AuthController) and error mapping (GlobalExceptionHandler)
service/      Business logic (AuthService, JwtService) and domain exceptions
repository/   Database access interfaces (UserAccountRepository)
domain/       Database entity classes (UserAccount)
dto/          Immutable request/response data records
config/       Spring Security and typed YAML configuration properties
```

Each layer only talks to the layer directly below it (`controller` → `service` → `repository` → `domain`). ArchUnit enforces this automatically during `mvn test`.

## 2. Core Technologies Explained

### Spring Boot
Spring Boot starts an embedded web server (Tomcat) and automatically wires components together using **dependency injection**. Instead of calling `new AuthService(...)` manually, classes annotated with `@RestController`, `@Service`, or `@Configuration` declare what they need in their constructor and Spring supplies it.

### Spring Data JPA & H2
- **`UserAccount`** (`@Entity`) maps directly to a database table named `users`.
- **`UserAccountRepository`** extends `JpaRepository<UserAccount, UUID>`. Spring generates SQL queries at runtime purely from method names like `findByUsername` and `existsByEmail`.
- **H2** is a lightweight Java database stored as files inside `./data/shed-planner-auth-db.mv.db`. When running automated tests, `src/test/resources/application-test.yml` switches to an in-memory database (`jdbc:h2:mem:...`) so tests stay fast and never pollute disk files.

### Spring Security, BCrypt & JWT
- **BCrypt (`PasswordEncoder`)**: Passwords are never stored in plain text. `passwordEncoder.encode(...)` creates a salted one-way hash; `passwordEncoder.matches(...)` checks login attempts.
- **JWT (JSON Web Token)**: After registration or login, `JwtService` creates a signed token containing `sub` (username), `uid` (user UUID), `iat` (issued at), and `exp` (expiration). Because the token is cryptographically signed with HMAC-SHA256 (`shed.jwt.secret`), other services can ask `/api/auth/validate` to verify it without storing server-side sessions.
- **Stateless CSRF note**: Browser session cookies aren't used here; requests send an `Authorization: Bearer <token>` header, so CSRF protection is safely disabled in `SecurityConfig` (documented in `config/spotbugs-exclude.xml`).

### Java `record`s & Lombok
- Request and response DTOs use Java `record`s — concise, immutable data carriers with automatic getters, `equals`, `hashCode`, and `toString`.
- `UserAccount` uses **Lombok** (`@Getter`, `@Setter`, `@Builder`) because JPA entities require mutable fields and a no-arg constructor. Root `lombok.config` adds `@Generated` so JaCoCo excludes boilerplate Lombok code from coverage metrics.

## 3. Spring Cloud Contract (Producer Side)

YAML contract files live in `src/test/resources/contracts/auth/`:
- `register_user.yml`
- `login_user.yml`
- `validate_valid_token.yml`
- `validate_invalid_token.yml`

During `mvn install`, the `spring-cloud-contract-maven-plugin`:
1. Generates JUnit 5 MockMvc tests extending `BaseContractTest`.
2. Runs those tests against `AuthController` (with `AuthService` mocked to return deterministic fixtures).
3. Packages WireMock JSON stubs into `shed-planner-auth-0.0.1-SNAPSHOT-stubs.jar` in your local `~/.m2` repository so `shed-planner-service` and `shed-planner-jsf` can verify they call this API accurately.

## 4. Testing & Static Analysis Tools

| Tool | What It Checks | Where Configured |
| :--- | :--- | :--- |
| **JUnit 5 + Mockito + MockMvc** | Unit tests (`JwtServiceTest`, `AuthServiceTest`), web slice tests (`AuthControllerTest`), and full H2 integration flow (`AuthControllerIntegrationTest`) | `src/test/java/` |
| **ArchUnit** | Verifies layering, `*Controller`/`*Service` naming, no `@Autowired` field injection, no `System.out`, and no package cycles | `ArchitectureTest.java` |
| **Spotless** | Checks/formats Java files with Google Java Format (`mvn spotless:apply` fixes issues automatically) | Root `pom.xml` |
| **SpotBugs + FindSecBugs** | Scans compiled bytecode for bugs and security issues (e.g., weak crypto, injection risks) | Root `pom.xml`, `config/spotbugs-exclude.xml` |
| **PMD** | Scans Java source for code smells, unused variables, and bad practices | Root `pom.xml`, `config/pmd-ruleset.xml` |
| **JaCoCo** | Measures line coverage during tests and fails `mvn verify` if coverage falls below 80% | Root `pom.xml`, `lombok.config` |
| **PITest** | Mutates your compiled code (e.g., flipping `if` conditions) and checks that your unit tests catch the breakages | Root `pom.xml` (`target/pit-reports/`) |
| **OWASP Dependency-Check** | Checks all Maven dependencies against the NVD CVE database when run with `-Powasp` | Root `pom.xml`, `config/owasp-suppressions.xml` |

> **Tip:** Set the `NVD_API_KEY` environment variable before running `mvn verify -Powasp` so NVD database updates finish quickly.
