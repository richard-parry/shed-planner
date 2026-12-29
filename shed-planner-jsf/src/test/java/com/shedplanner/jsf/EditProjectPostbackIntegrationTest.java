package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EditProjectPostbackIntegrationTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final Pattern VIEW_STATE_PATTERN =
      Pattern.compile("name=\"jakarta\\.faces\\.ViewState\"[^>]*value=\"([^\"]+)\"");
  private static final Pattern LOGIN_SUBMIT_PATTERN =
      Pattern.compile("type=\"submit\"[^>]*name=\"(loginForm:[^\"]+)\"");

  @LocalServerPort private int port;

  @MockitoBean private AuthServiceClient authServiceClient;
  @MockitoBean private PlannerServiceClient plannerServiceClient;
  @MockitoBean private GeminiServiceClient geminiServiceClient;
  @MockitoBean private ProjectCoachClient projectCoachClient;

  @Test
  void editDesignFlowAndTabbedDashboardRenderAndUpdateInPlace() throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.listProjects("tok")).thenReturn(List.of());
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(false, "", null, false, "", "", "AUTO"));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(projectCoachClient.getConversation("tok", PROJECT_ID)).thenReturn(Optional.empty());

    ProjectDetailDto initialProject =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Garden Shed",
            "Compact timber shed",
            Instant.parse("2026-01-15T10:00:00Z"),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("height", "2.2", "m"),
                new ProjectParameterDto("roof_type", "Apex Roof", ""),
                new ProjectParameterDto("base_material", "Paving Slabs", "")),
            List.of(
                new MaterialItemDto(
                    "Timber",
                    new BigDecimal("10"),
                    "lengths",
                    new BigDecimal("180.00"),
                    "Merchant",
                    "Wall Framing")),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                false, "NOT_CHECKED", "Not checked", "", 2.6, 2.2, 7.2, List.of(), List.of()),
            null,
            List.of(),
            List.of());

    ProjectDetailDto updatedProject =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Garden Workshop",
            "Expanded workshop shed",
            Instant.parse("2026-01-15T10:00:00Z"),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "3.0", "m"),
                new ProjectParameterDto("length", "4.0", "m"),
                new ProjectParameterDto("height", "2.2", "m"),
                new ProjectParameterDto("roof_type", "Pent Roof", ""),
                new ProjectParameterDto("base_material", "Poured Concrete", ""),
                new ProjectParameterDto("uk_planning_check", "true", ""),
                new ProjectParameterDto("uk_planning_boundary", "within_2m", "")),
            List.of(
                new MaterialItemDto(
                    "Timber",
                    new BigDecimal("16"),
                    "lengths",
                    new BigDecimal("288.00"),
                    "Merchant",
                    "Wall Framing")),
            List.of(),
            List.of(),
            new UkPlanningAssessmentDto(
                true,
                "PLANNING_PERMISSION_LIKELY_REQUIRED",
                "Planning Permission Likely Required",
                "Exceeds boundary height limit.",
                2.7,
                2.2,
                12.0,
                List.of(
                    new PlanningRuleCheckDto(
                        "Overall Height Limit", "FAIL", "Max 2.50m", "2.70m exceeds limit")),
                List.of()),
            null,
            List.of(),
            List.of());

    when(plannerServiceClient.getProject("tok", PROJECT_ID))
        .thenReturn(initialProject)
        .thenReturn(initialProject)
        .thenReturn(updatedProject);
    when(plannerServiceClient.updateProject(
            eq("tok"), eq(PROJECT_ID), any(CreateProjectRequest.class)))
        .thenReturn(updatedProject);

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      // Plan page initially shows muted disabled indicator dot and all 5 tabs
      HttpResponse<String> initialPlan = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(initialPlan.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(initialPlan.body())
          .contains("plan-sticky-shell")
          .contains("Edit Design")
          .contains("editId=" + PROJECT_ID)
          .contains("Design &amp; Visuals")
          .contains("Materials &amp; Cost")
          .contains("Cut List")
          .contains("Planning &amp; Engineering")
          .contains("Build Guide &amp; Coach")
          .contains("tab-dot-disabled")
          .contains("plan-tab-muted")
          .contains("2.4m × 3.0m × 2.2m")
          .contains("Apex Roof")
          .contains("£180.00")
          .contains("id=\"panel-design\"")
          .contains("class=\"card print-only\"")
          .contains("id=\"panel-materials\"")
          .contains("id=\"panel-cutlist\"")
          .contains("id=\"panel-planning\"")
          .contains("id=\"panel-build\"");

      // Edit page loads pre-populated in edit mode and hides template dropdown
      HttpResponse<String> editGet = get(client, "/new-project.xhtml?editId=" + PROJECT_ID);
      assertThat(editGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(editGet.body())
          .contains("Edit Shed Design")
          .contains("Save Changes")
          .contains("value=\"Garden Shed\"")
          .contains("Compact timber shed")
          .doesNotContain("Base Off Existing Project");
      String editViewState = extractMatch(VIEW_STATE_PATTERN, editGet.body(), "edit ViewState");

      // Submit edits
      Map<String, String> editForm = new LinkedHashMap<>();
      editForm.put("createProjectForm", "createProjectForm");
      editForm.put("createProjectForm:editId", PROJECT_ID.toString());
      editForm.put("createProjectForm:name", "Garden Workshop");
      editForm.put("createProjectForm:description", "Expanded workshop shed");
      editForm.put("createProjectForm:width", "3.0");
      editForm.put("createProjectForm:length", "4.0");
      editForm.put("createProjectForm:height", "2.2");
      editForm.put("createProjectForm:baseMaterial", "Poured Concrete");
      editForm.put("createProjectForm:roofType", "Pent Roof");
      editForm.put("createProjectForm:ukPlanningCheck", "on");
      editForm.put("createProjectForm:submitProjectBtn", "Save Changes");
      editForm.put("jakarta.faces.ViewState", editViewState);

      HttpResponse<String> editPost = postForm(client, "/new-project.xhtml", editForm);
      assertThat(editPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      String redirectLocation = editPost.headers().firstValue("Location").orElse("");
      assertThat(redirectLocation).contains("/project-plan.xhtml?id=" + PROJECT_ID);

      ArgumentCaptor<CreateProjectRequest> captor =
          ArgumentCaptor.forClass(CreateProjectRequest.class);
      verify(plannerServiceClient).updateProject(eq("tok"), eq(PROJECT_ID), captor.capture());
      assertThat(captor.getValue().name()).isEqualTo("Garden Workshop");
      assertThat(captor.getValue().description()).isEqualTo("Expanded workshop shed");

      // Redirected plan page shows updated specs and fail dot on Planning & Safety tab
      HttpResponse<String> updatedPlan = get(client, redirectLocation);
      assertThat(updatedPlan.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(updatedPlan.body())
          .contains("Garden Workshop")
          .contains("3.0m × 4.0m × 2.2m")
          .contains("Pent Roof")
          .contains("£288.00")
          .contains("UK PD: Permission Needed")
          .contains("tab-dot-fail");
    }
  }

  private void authenticate(HttpClient client) throws IOException, InterruptedException {
    HttpResponse<String> loginGet = get(client, "/login.xhtml");
    assertThat(loginGet.statusCode()).isEqualTo(HttpStatus.OK.value());
    String viewState = extractMatch(VIEW_STATE_PATTERN, loginGet.body(), "login ViewState");
    String submitName = extractMatch(LOGIN_SUBMIT_PATTERN, loginGet.body(), "login submit button");

    Map<String, String> loginForm = new LinkedHashMap<>();
    loginForm.put("loginForm", "loginForm");
    loginForm.put("loginForm:username", "alice");
    loginForm.put("loginForm:password", "secret");
    loginForm.put(submitName, "Sign In");
    loginForm.put("jakarta.faces.ViewState", viewState);

    HttpResponse<String> loginPost = postForm(client, "/login.xhtml", loginForm);
    assertThat(loginPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
  }

  private HttpResponse<String> get(HttpClient client, String pathOrUrl)
      throws IOException, InterruptedException {
    URI uri = pathOrUrl.startsWith("http") ? URI.create(pathOrUrl) : uri(pathOrUrl);
    HttpRequest request = HttpRequest.newBuilder(uri).GET().build();
    return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private HttpResponse<String> postForm(HttpClient client, String path, Map<String, String> fields)
      throws IOException, InterruptedException {
    String body =
        fields.entrySet().stream()
            .map(
                entry ->
                    URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    HttpRequest request =
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private URI uri(String path) {
    return URI.create("http://localhost:" + port + path);
  }

  private String extractMatch(Pattern pattern, String html, String description) {
    Matcher matcher = pattern.matcher(html);
    assertThat(matcher.find()).as("Expected %s in response", description).isTrue();
    return matcher.group(1);
  }
}
