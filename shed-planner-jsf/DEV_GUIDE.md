# Developer Guide: `shed-planner-jsf`

This guide explains how `shed-planner-jsf` works for developers with little or no experience in Jakarta Faces (JSF), JoinFaces, or the contract/quality tools used in this repository.

## 1. How the Module Is Organized

```text
src/main/java/com/shedplanner/jsf/
  config/   RestClient beans, typed properties, and "/" → "/login.xhtml" redirect
  dto/      Immutable Java record DTOs matching the backend REST APIs
  client/   AuthServiceClient & PlannerServiceClient (using Spring RestClient)
  web/      JSF backing beans (UserSessionBean, AuthBean, ProjectsBean, CreateProjectBean, ProjectPlanBean, AdminDbBean, ShedOptionInfo) and FacesNotifier

src/main/resources/META-INF/resources/
  templates/layout.xhtml    Shared page shell (hamburger menu, clickable Shed Planner title, logout button, messages)
  resources/css/styles.css  Tile grid (CSS Grid), hamburger dropdown, tooltip popovers, form, and card styling
  login.xhtml               Sign-in page
  register.xhtml            New-user registration page
  projects.xhtml            Welcome screen with project tiles
  new-project.xhtml         Dedicated create-project screen with optional shed parameters and tooltips
  project-plan.xhtml        Dedicated build plan screen (materials total + stage instructions and per-stage materials)
  admin-db.xhtml            Admin-only H2 database console launcher
```

## 2. Jakarta Faces (JSF) & JoinFaces Basics

- **What is JoinFaces?** Traditional JSF apps had to be packaged as `.war` files and deployed to an external application server. JoinFaces lets JSF (Jakarta Faces 4.0) run seamlessly inside a normal Spring Boot JAR with embedded Tomcat.
- **Facelets (`.xhtml`)**: Pages are XML-based HTML templates that reuse `/templates/layout.xhtml` via `<ui:composition>` and `<ui:define>`.
- **Expression Language (`#{...}`)**: Connects UI components directly to Spring beans. For example, `<h:inputText value="#{authBean.username}"/>` binds the text input to `AuthBean.getUsername()` / `setUsername()`, and `<h:commandButton action="#{authBean.login}"/>` calls `AuthBean.login()` when clicked.
- **Bean Scopes**:
  - **`@SessionScope` (`UserSessionBean`)**: Lives for the duration of a user's browser session and stores only serializable strings (`token`, `userId`, `username`).
  - **`@RequestScope` (`AuthBean`, `ProjectsBean`)**: Created fresh for every HTTP request, keeping form state isolated and clean.
- **Page Protection (`<f:viewAction>`)**: `projects.xhtml` runs `#{projectsBean.init}` before rendering. If `userSession.isLoggedIn()` is `false`, it redirects straight to `/login.xhtml?faces-redirect=true`.
- **Why `FacesNotifier`?** Wrapping `FacesContext.getCurrentInstance()` behind an interface allows `AuthBean` and `ProjectsBean` to be unit-tested cleanly with Mockito without mocking static methods.
- **Safe diagram rendering**: On this initial pass, `projects.xhtml` displays diagram `contentRef` values with `escape="true"` so untrusted markup can never introduce XSS vulnerabilities.

## 3. Talking to Backend Services

`AuthServiceClient` and `PlannerServiceClient` use Spring's `RestClient` configured in `RestClientConfig` with URLs from `application.yml`. Any HTTP error (4xx/5xx) or connection error is wrapped in `RemoteServiceException` with a user-friendly message shown via `<h:messages>`.

## 4. Spring Cloud Contract (Consumer Side)

Both client classes are verified against real WireMock stubs produced by the backend modules:
- `AuthServiceClientContractTest` starts `com.shedplanner:shed-planner-auth:+:stubs` and tests `register` and `login`.
- `PlannerServiceClientContractTest` starts `com.shedplanner:shed-planner-service:+:stubs` and tests `listProjects`, `createProject`, `getProject`, and `401 Unauthorized` handling.

If a backend module changes a URL, header, or JSON field, these tests fail immediately during `mvn install`.

## 5. Testing & Static Analysis Tools

| Tool | Role in This Module |
| :--- | :--- |
| **JUnit 5 + Mockito + MockRestServiceServer** | Unit tests for beans, clients, and redirect controller |
| **JsfSmokeIntegrationTest** | Boots the real Spring Boot + JoinFaces server on a random port and verifies `/login.xhtml` and `/register.xhtml` render HTTP 200 |
| **ArchUnit** | Enforces `Web` → `Client` → `Dto` layering, no field injection, no generic exceptions, no package cycles |
| **Spotless** | Enforces Google Java Format (`mvn spotless:apply`) |
| **SpotBugs + FindSecBugs** | Bytecode bug and security analysis |
| **PMD** | Style and code-smell analysis (`config/pmd-ruleset.xml`) |
| **JaCoCo** | Enforces >= 80% line coverage (ignores Lombok `@Generated` code) |
| **PITest** | Mutation testing against unit tests (`mvn verify`; skip with `-Dpitest.skip=true`) |
| **OWASP Dependency-Check** | CVE vulnerability scanning (`mvn verify -Powasp`) |
