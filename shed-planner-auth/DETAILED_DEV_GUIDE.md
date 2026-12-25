# Detailed Developer Guide: `shed-planner-auth`

This guide documents every production class in `shed-planner-auth` (`com.shedplanner.auth`, **18 Java types**) and traces each runtime process step by step. For a quick architectural overview, see [DEV_GUIDE.md](DEV_GUIDE.md).

---

## 1. Module Configuration (`application.yml`)

| Property | Env Var | Default | Purpose |
| :--- | :--- | :--- | :--- |
| `server.port` | — | `8081` | Embedded Tomcat HTTP port |
| `shed.data-dir` | `SHED_DATA_DIR` | `./data` | Directory holding `shed-planner-auth-db.mv.db` (`/app/data` in Docker) |
| `shed.admin.username` | `SHED_ADMIN_USERNAME` | `admin` | Username granted `ROLE_ADMIN` for `/h2-console/**` |
| `shed.h2.cookie-secure` | `SHED_H2_COOKIE_SECURE` | `false` | Sets `Secure` attribute on the `SHED_H2_TOKEN` cookie |
| `shed.jwt.secret` | `SHED_JWT_SECRET` | Base64 dev secret | Base64-encoded HMAC-SHA256 signing key (256-bit+) |
| `shed.jwt.expiration-ms` | — | `86400000` (24h) | JWT expiration window in milliseconds |
| `spring.datasource.url` | — | `jdbc:h2:file:${shed.data-dir}/shed-planner-auth-db;AUTO_SERVER=TRUE` | Persistent H2 database (`jdbc:h2:mem:auth-test-db;DB_CLOSE_DELAY=-1` in tests) |
| `spring.jpa.hibernate.ddl-auto` | — | `update` | Automatic schema updates (`create-drop` in tests) |
| `spring.jpa.open-in-view` | — | `false` | Disables Open-Session-in-View |
| `spring.h2.console.enabled` | — | `true` | Mounts H2's `WebServlet` at `/h2-console` |
| `spring.h2.console.settings.web-allow-others` | `SHED_H2_WEB_ALLOW_OTHERS` | `false` | `false` locally (loopback only); `true` in Docker Compose for bridge gateway traffic |
| `management.endpoints.web.exposure.include` | — | `health` | Exposes `/actuator/health` |

---

## 2. Complete Class Catalog (18 Types)

### `com.shedplanner.auth` (1)
| Class | Role / Annotations | Key Methods |
| :--- | :--- | :--- |
| `AuthApplication` | `@SpringBootApplication`, `@ConfigurationPropertiesScan` | `main(String[] args)` — boots context and scans `@ConfigurationProperties` (`JwtProperties`) |

### `com.shedplanner.auth.config` (1)
| Class | Role / Annotations | Key Methods |
| :--- | :--- | :--- |
| `SecurityConfig` | `@Configuration`, `@EnableWebSecurity` | `securityFilterChain(HttpSecurity, AdminH2ConsoleFilter, ObjectMapper)`, `passwordEncoder()` (`BCryptPasswordEncoder`) |

### `com.shedplanner.auth.controller` (3)
| Class | Role / Annotations | Dependencies | Endpoints / Handlers |
| :--- | :--- | :--- | :--- |
| `AuthController` | `@RestController`, `@RequestMapping("/api/auth")`, `@RequiredArgsConstructor` | `AuthService` | `POST /api/auth/register` (`201`), `POST /api/auth/login` (`200`), `GET /api/auth/validate` (`200` / `401`) |
| `H2ConsoleAuthController` | `@RestController` | `AuthService`, `${shed.admin.username:admin}`, `${shed.h2.cookie-secure:false}` | `POST /h2-console-auth` (`application/x-www-form-urlencoded`, param `token`) → `303` / `401` / `403` |
| `GlobalExceptionHandler` | `@RestControllerAdvice` | — | Handles `DuplicateUserException`, `InvalidCredentialsException`, `MethodArgumentNotValidException` |

### `com.shedplanner.auth.security` (1)
| Class | Role / Annotations | Dependencies | Key Methods |
| :--- | :--- | :--- | :--- |
| `AdminH2ConsoleFilter` | `@Component`, extends `OncePerRequestFilter` | `AuthService`, `${shed.admin.username:admin}` | `doFilterInternal(...)` — extracts Bearer header or `SHED_H2_TOKEN` cookie on `/h2-console` paths and populates `SecurityContextHolder` |

### `com.shedplanner.auth.service` (5)
| Type | Kind / Annotations | Dependencies | Key Methods / Purpose |
| :--- | :--- | :--- | :--- |
| `AuthService` | `@Service`, `@RequiredArgsConstructor` | `UserAccountRepository`, `PasswordEncoder`, `JwtService` | `register(RegisterRequest)`, `login(LoginRequest)`, `validateToken(String)` |
| `JwtService` | `@Service`, `final class` | `JwtProperties` | `generateToken(UserAccount)`, `parseToken(String)`, nested record `TokenClaims(userId, username)` |
| `JwtProperties` | `@ConfigurationProperties(prefix = "shed.jwt")` record | — | `(String secret, long expirationMs)` |
| `DuplicateUserException` | `RuntimeException` | — | Thrown when username or normalized email already exists |
| `InvalidCredentialsException` | `RuntimeException` | — | Thrown when user is missing or BCrypt password check fails |

### `com.shedplanner.auth.repository` (1)
| Interface | Extends | Derived Queries |
| :--- | :--- | :--- |
| `UserAccountRepository` | `JpaRepository<UserAccount, UUID>` | `findByUsername(String)`, `existsByUsername(String)`, `existsByEmail(String)` |

### `com.shedplanner.auth.domain` (1)
| Entity | Table | Columns |
| :--- | :--- | :--- |
| `UserAccount` | `users` | `id` (`UUID`, `GenerationType.UUID`), `username` (`VARCHAR(60)`, unique, not null), `email` (`VARCHAR(255)`, unique, not null), `password_hash` (`VARCHAR(100)`, not null), `created_at` (`Instant`, not null) |

### `com.shedplanner.auth.dto` (5 Records)
- `RegisterRequest(username @NotBlank @Size(3..60), email @NotBlank @Email @Size<=255, password @NotBlank @Size(8..100))`
- `LoginRequest(username @NotBlank, password @NotBlank)`
- `AuthResponse(String token, String userId, String username)`
- `TokenValidationResponse(boolean valid, String userId, String username)`
- `ErrorResponse(String error, String message)`

---

## 3. Process-by-Process Walkthroughs

### 3.1 Startup, Key Initialization & Security Filter Chain
1. `AuthApplication.main` boots Spring Boot. `@ConfigurationPropertiesScan` binds `shed.jwt.secret` and `shed.jwt.expiration-ms` to `JwtProperties`.
2. `JwtService(JwtProperties)` decodes `properties.secret()` via `Decoders.BASE64.decode(...)` and builds an HMAC-SHA `SecretKey` via `Keys.hmacShaKeyFor(keyBytes)`.
3. `SecurityConfig.passwordEncoder()` registers a `BCryptPasswordEncoder` bean.
4. `SecurityConfig.securityFilterChain(...)` configures:
   - CSRF disabled (stateless Bearer API).
   - `X-Frame-Options: SAMEORIGIN` so the H2 console iframe UI works.
   - `SessionCreationPolicy.STATELESS`.
   - `AuthenticationEntryPoint`: writes `401 Unauthorized` JSON `ErrorResponse("UNAUTHORIZED", "Authentication required")`.
   - `AccessDeniedHandler`: writes `403 Forbidden` JSON `ErrorResponse("FORBIDDEN", "Administrator access required")`.
   - Route rules:
     - `/api/auth/**`, `/actuator/health`, `/h2-console-auth` → `permitAll()`
     - `/h2-console`, `/h2-console/**` → `hasRole("ADMIN")`
     - `anyRequest()` → `authenticated()`
   - Registers `AdminH2ConsoleFilter` before `UsernamePasswordAuthenticationFilter`.

### 3.2 User Registration (`POST /api/auth/register`)
```text
Client
  └─> AuthController.register(@Valid RegisterRequest)
        └─> AuthService.register(request)  [@Transactional]
              ├─> normalize: username.trim(), email.trim().toLowerCase(Locale.ROOT)
              ├─> userAccountRepository.existsByUsername(normalizedUsername)
              │     └─ true  ──> DuplicateUserException("Username is already registered") ──> 409 CONFLICT
              ├─> userAccountRepository.existsByEmail(normalizedEmail)
              │     └─ true  ──> DuplicateUserException("Email is already registered") ──> 409 CONFLICT
              ├─> passwordEncoder.encode(request.password())  [BCrypt salted hash]
              ├─> userAccountRepository.save(UserAccount)     [assigns UUID, inserts into users]
              ├─> jwtService.generateToken(saved)
              │     └─ Jwts.builder().subject(username).claim("uid", id).issuedAt(now).expiration(now+exp).signWith(key)
              └─> returns AuthResponse(token, id, username) ──> 201 Created
```
- Bean Validation errors (`RegisterRequest` constraints) trigger `MethodArgumentNotValidException` → `400 VALIDATION_ERROR`.

### 3.3 User Login (`POST /api/auth/login`)
```text
Client
  └─> AuthController.login(@Valid LoginRequest)
        └─> AuthService.login(request)  [@Transactional(readOnly = true)]
              ├─> normalizedUsername = request.username().trim()
              ├─> userAccountRepository.findByUsername(normalizedUsername)
              │     └─ empty ──> InvalidCredentialsException ──> 401 UNAUTHORIZED
              ├─> passwordEncoder.matches(request.password(), user.getPasswordHash())
              │     └─ false ──> InvalidCredentialsException ──> 401 UNAUTHORIZED
              ├─> jwtService.generateToken(user)
              └─> returns AuthResponse(token, user.id, user.username) ──> 200 OK
```
- Note: Both missing-user and wrong-password paths return the identical message `"Invalid username or password"` to avoid user enumeration.

### 3.4 Token Validation (`GET /api/auth/validate`)
```text
shed-planner-service (AuthClient) / Client
  └─> AuthController.validate(@RequestHeader("Authorization"))
        └─> AuthService.validateToken(authorizationHeader)
              ├─> requires non-null header starting with "Bearer "
              ├─> strips prefix & trims token
              └─> jwtService.parseToken(token)
                    ├─> Jwts.parser().verifyWith(signingKey).build().parseSignedClaims(token)
                    ├─> checks non-blank subject (username) and "uid" claim (userId)
                    └─> catches JwtException | IllegalArgumentException -> Optional.empty()
              ├─> present ──> 200 OK TokenValidationResponse(true, userId, username)
              └─> empty   ──> 401 Unauthorized ErrorResponse("UNAUTHORIZED", "Invalid or expired token")
```

### 3.5 Admin H2 Database Console Handshake & Filtering
1. **Cookie Handshake (`POST /h2-console-auth`)**:
   - Triggered by `admin-db.xhtml` in `shed-planner-jsf` posting form field `token` (`application/x-www-form-urlencoded`) in a new browser tab.
   - `H2ConsoleAuthController.authenticateH2Console(token)`:
     - Blank/missing token → `401 UNAUTHORIZED`.
     - Calls `authService.validateToken("Bearer " + token.trim())`; empty → `401 UNAUTHORIZED`.
     - Checks `adminUsername.equals(user.username())`; mismatch → `403 FORBIDDEN`.
     - Emits `Set-Cookie: SHED_H2_TOKEN=<token>; Path=/h2-console; HttpOnly; SameSite=Lax` (plus `Secure` if `shed.h2.cookie-secure=true`).
     - Returns `303 See Other` with `Location: /h2-console`.
2. **Request Filtering (`AdminH2ConsoleFilter.doFilterInternal`)**:
   - Checks `isH2ConsolePath(request)` (`uri.equals("/h2-console")` or `uri.startsWith("/h2-console/")`).
   - `extractToken(request)` reads `Authorization: Bearer <token>` first; otherwise scans cookies for `SHED_H2_TOKEN`.
   - Calls `authService.validateToken("Bearer " + token)`.
   - If valid, `setAuthentication(user)` grants `ROLE_USER`, plus `ROLE_ADMIN` **only** when `adminUsername.equals(user.username())`, placing a `UsernamePasswordAuthenticationToken` in `SecurityContextHolder`.
   - `SecurityConfig` enforces `hasRole("ADMIN")` on `/h2-console` and `/h2-console/**` (`401` if no auth, `403` if non-admin).
3. **Docker vs Local Note**:
   - Locally, `web-allow-others` is `false` (loopback only), and the H2 file lives at `./data/shed-planner-auth-db.mv.db`.
   - In `docker-compose.yml`, port `8081` is published to `127.0.0.1:8081:8081`, `SHED_DATA_DIR=/app/data` maps to the `shed-auth-data` volume, and `SHED_H2_WEB_ALLOW_OTHERS=true` permits connections arriving through the Docker bridge gateway into H2's `WebServlet`.
   - When the user logs out in `shed-planner-jsf`, `AuthBean.logout()` expires `SHED_H2_TOKEN` (`Path=/h2-console`, `Max-Age=0`), revoking browser console access.

### 3.6 `GlobalExceptionHandler` Matrix
| Exception | HTTP Status | `ErrorResponse.error` | `ErrorResponse.message` |
| :--- | :--- | :--- | :--- |
| `DuplicateUserException` | `409 Conflict` | `CONFLICT` | `ex.getMessage()` |
| `InvalidCredentialsException` | `401 Unauthorized` | `UNAUTHORIZED` | `ex.getMessage()` |
| `MethodArgumentNotValidException` | `400 Bad Request` | `VALIDATION_ERROR` | `"; "`-joined field error default messages |

---

## 4. Producer Contracts (`src/test/resources/contracts/auth/`)

Verified by `BaseContractTest` (MockMvc, `AuthService` mocked) and published as `shed-planner-auth-0.0.1-SNAPSHOT-stubs.jar`:
1. `register_user.yml` — `POST /api/auth/register` → `201 Created`
2. `login_user.yml` — `POST /api/auth/login` → `200 OK`
3. `validate_valid_token.yml` — `GET /api/auth/validate` with valid Bearer token → `200 OK` (`valid: true`)
4. `validate_invalid_token.yml` — `GET /api/auth/validate` with invalid Bearer token → `401 Unauthorized`
