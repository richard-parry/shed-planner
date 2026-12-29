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
import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProjectPlanPriority3IntegrationTest {

  private static final UUID PROJECT_1 = UUID.fromString("55555555-5555-5555-5555-555555555555");
  private static final UUID PROJECT_2 = UUID.fromString("66666666-6666-6666-6666-666666666666");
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
  void servesCsvExportsRendersPriority3SectionsAndSupportsCompareAndDuplicate() throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(false, "", null, false, "", "", "AUTO"));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_1)).thenReturn(Optional.empty());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_1)).thenReturn(Optional.empty());
    when(projectCoachClient.getConversation("tok", PROJECT_1)).thenReturn(Optional.empty());

    ProjectDetailDto p1 = sampleDetail(PROJECT_1, "Apex Workshop", "1250.00", "2.4", "3.0");
    ProjectDetailDto p2 = sampleDetail(PROJECT_2, "Compact Pent", "890.00", "1.8", "2.4");
    when(plannerServiceClient.listProjects("tok"))
        .thenReturn(
            List.of(
                new ProjectSummaryDto(
                    PROJECT_1, p1.name(), p1.description(), p1.createdAt(), "<svg/>", "<svg/>"),
                new ProjectSummaryDto(
                    PROJECT_2, p2.name(), p2.description(), p2.createdAt(), "<svg/>", "<svg/>")));
    when(plannerServiceClient.getProject("tok", PROJECT_1)).thenReturn(p1);
    when(plannerServiceClient.getProject("tok", PROJECT_2)).thenReturn(p2);
    when(plannerServiceClient.createProject(eq("tok"), any(CreateProjectRequest.class)))
        .thenReturn(p1);

    try (HttpClient anon =
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()) {
      HttpResponse<byte[]> unauth =
          anon.send(
              HttpRequest.newBuilder(uri("/projects/" + PROJECT_1 + "/materials.csv"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofByteArray());
      assertThat(unauth.statusCode()).isEqualTo(HttpStatus.FOUND.value());
    }

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> planPage = get(client, "/project-plan.xhtml?id=" + PROJECT_1);
      assertThat(planPage.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planPage.body())
          .contains("plan3dViewport")
          .contains("3D Model")
          .contains("Framing X-Ray")
          .contains("Lift Roof")
          .contains("Open Door")
          .contains("1.75m Scale")
          .contains("shed-3d-viewer.js")
          .contains("By Build Category")
          .contains("By Supplier")
          .contains("Use Your Own Supplier Prices")
          .contains("Reset to Plan Estimates")
          .contains("Stock-Length Cutting &amp; Nesting Plan")
          .contains("3.6m stock")
          .contains("Planning &amp; Engineering")
          .contains("Structural Span Checks")
          .contains("Floor Joists")
          .contains("/projects/" + PROJECT_1 + "/materials.csv")
          .contains("/projects/" + PROJECT_1 + "/cut-list.csv");

      HttpResponse<String> matCsv = get(client, "/projects/" + PROJECT_1 + "/materials.csv");
      assertThat(matCsv.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(matCsv.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
          .startsWith("text/csv");
      assertThat(matCsv.headers().firstValue("X-Content-Type-Options").orElse(""))
          .isEqualTo("nosniff");
      assertThat(matCsv.body()).contains("'=Formula Material").contains("1250.00");

      HttpResponse<String> cutCsv = get(client, "/projects/" + PROJECT_1 + "/cut-list.csv");
      assertThat(cutCsv.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(cutCsv.body()).contains("Internal Floor Joists");

      HttpResponse<String> projectsPage = get(client, "/projects.xhtml");
      assertThat(projectsPage.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(projectsPage.body()).contains("Compare Selected").contains("Duplicate");
      String viewState =
          extractMatch(VIEW_STATE_PATTERN, projectsPage.body(), "projects ViewState");

      Map<String, String> compareForm = new LinkedHashMap<>();
      compareForm.put("projectsActionForm", "projectsActionForm");
      compareForm.put("projectsActionForm:selectedCompareIds", PROJECT_1 + "," + PROJECT_2);
      compareForm.put("projectsActionForm:duplicateProjectId", "");
      compareForm.put("projectsActionForm:compareSelectedBtn", "Compare Selected");
      compareForm.put("jakarta.faces.ViewState", viewState);
      HttpResponse<String> compareResp = postForm(client, "/projects.xhtml", compareForm);
      assertThat(compareResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(compareResp.body())
          .contains("Side-by-Side Project Comparison")
          .contains("Apex Workshop")
          .contains("Compact Pent")
          .contains("Lowest Cost");

      String nextViewState =
          extractMatch(VIEW_STATE_PATTERN, compareResp.body(), "compare ViewState");
      Map<String, String> dupForm = new LinkedHashMap<>();
      dupForm.put("projectsActionForm", "projectsActionForm");
      dupForm.put("projectsActionForm:selectedCompareIds", "");
      dupForm.put("projectsActionForm:duplicateProjectId", PROJECT_1.toString());
      dupForm.put("projectsActionForm:duplicateSubmitBtn", "Duplicate");
      dupForm.put("jakarta.faces.ViewState", nextViewState);
      HttpResponse<String> dupResp = postForm(client, "/projects.xhtml", dupForm);
      assertThat(dupResp.statusCode()).isEqualTo(HttpStatus.FOUND.value());

      ArgumentCaptor<CreateProjectRequest> captor =
          ArgumentCaptor.forClass(CreateProjectRequest.class);
      verify(plannerServiceClient).createProject(eq("tok"), captor.capture());
      assertThat(captor.getValue().name()).isEqualTo("Apex Workshop (Copy)");
    }
  }

  private static ProjectDetailDto sampleDetail(
      UUID id, String name, String cost, String width, String length) {
    return new ProjectDetailDto(
        id,
        "u1",
        name,
        "Desc for " + name,
        Instant.parse("2026-01-15T10:00:00Z"),
        "<svg/>",
        "<svg/>",
        List.of(
            new ProjectParameterDto("width", width, "m"),
            new ProjectParameterDto("length", length, "m"),
            new ProjectParameterDto("roof_type", "Apex Roof", ""),
            new ProjectParameterDto("base_material", "Paving Slabs", "")),
        List.of(
            new MaterialItemDto(
                "=Formula Material",
                BigDecimal.TEN,
                "lengths",
                new BigDecimal(cost),
                "Travis Perkins",
                "Wall Framing")),
        List.of(),
        List.of(
            new CutListItemDto(
                "Stage 2: Floor",
                "Internal Floor Joists",
                "47x100mm (2x4) C24",
                7,
                "1906mm",
                "Standard stock lengths",
                "Fix flush")),
        null,
        null,
        List.of(
            new StructuralCheckDto(
                "Floor Joists", "47x100mm (2x4) C24", 400, 0.0, 2.04, 0, "PASS", "Solid base")),
        List.of(
            new StockCuttingBarDto(
                "Stage 2: Floor",
                "47x100mm (2x4) C24",
                3600,
                2,
                List.of(
                    new StockCutSegmentDto("2400mm", 2400, false),
                    new StockCutSegmentDto("Noggin 353mm", 353, true)),
                847,
                23.5)));
  }

  private void authenticate(HttpClient client) throws IOException, InterruptedException {
    HttpResponse<String> loginGet = get(client, "/login.xhtml");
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

  private HttpResponse<String> get(HttpClient client, String path)
      throws IOException, InterruptedException {
    return client.send(
        HttpRequest.newBuilder(uri(path)).GET().build(),
        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
    return client.send(
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build(),
        HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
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
