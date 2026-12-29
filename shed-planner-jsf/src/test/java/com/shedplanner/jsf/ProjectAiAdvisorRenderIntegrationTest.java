package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.BuildScheduleSessionDto;
import com.shedplanner.jsf.dto.DesignAuditFindingDto;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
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
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProjectAiAdvisorRenderIntegrationTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final Instant NOW = Instant.parse("2026-01-15T10:00:00Z");
  private static final Pattern VIEW_STATE_PATTERN =
      Pattern.compile("name=\"jakarta\\.faces\\.ViewState\"[^>]*value=\"([^\"]+)\"");
  private static final Pattern LOGIN_SUBMIT_PATTERN =
      Pattern.compile("type=\"submit\"[^>]*name=\"(loginForm:[^\"]+)\"");

  @LocalServerPort private int port;

  @MockitoBean private AuthServiceClient authServiceClient;
  @MockitoBean private PlannerServiceClient plannerServiceClient;
  @MockitoBean private GeminiServiceClient geminiServiceClient;
  @MockitoBean private ProjectCoachClient projectCoachClient;
  @MockitoBean private ProjectAiAdvisorClient advisorClient;

  @Test
  void rendersAllSavedAiAdvisorReportsIncludingWeekendScheduleSessions() throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.listProjects("tok")).thenReturn(List.of());
    when(plannerServiceClient.getProject("tok", PROJECT_ID))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Garden Shed",
                "3m by 2m timber shed",
                NOW,
                "<svg/>",
                "<svg/>",
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(projectCoachClient.getConversation("tok", PROJECT_ID)).thenReturn(Optional.empty());

    when(advisorClient.getDesignAudit("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new DesignAuditReportDto(
                    PROJECT_ID,
                    "LocalAI",
                    "gemma-3-4b-it",
                    NOW,
                    "SOLID",
                    "Strong design overall.",
                    new BigDecimal("35.00"),
                    List.of(
                        new DesignAuditFindingDto(
                            "WASTE",
                            "MEDIUM",
                            "Tighten length to 3.0m",
                            "Reduces offcut waste.",
                            "Trim 100mm off length.",
                            "Saves £35.")))));
    when(advisorClient.getMaterialSubstitutions("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new MaterialSubstitutionReportDto(
                    PROJECT_ID,
                    "LOWEST_COST",
                    "LocalAI",
                    "gemma-3-4b-it",
                    NOW,
                    "Catalog swap available.",
                    new BigDecimal("400.00"),
                    new BigDecimal("-25.00"),
                    List.of(
                        new MaterialSubstitutionOptionDto(
                            "22mm Flooring Boards",
                            "18mm OSB3 Sheet",
                            "Travis Perkins",
                            "CHEAPER",
                            new BigDecimal("-25.00"),
                            "Lower cost",
                            "Less moisture tolerant",
                            "OK on 400mm centres.")))));
    when(advisorClient.getWeekendSchedule("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new WeekendScheduleReportDto(
                    PROJECT_ID,
                    "INTERMEDIATE",
                    2,
                    6,
                    "STANDARD_DIY_POWER_TOOLS",
                    "LocalAI",
                    "gemma-3-4b-it",
                    NOW,
                    2,
                    18,
                    "Two dry weekends.",
                    List.of("Check timber delivery"),
                    List.of(
                        new BuildScheduleSessionDto(
                            1,
                            "Weekend 1 - Saturday",
                            "Base & Floor Frame",
                            6,
                            List.of("Lay paving slabs square"),
                            true,
                            "Avoid heavy rain.",
                            true,
                            "Two helpers for floor lift.")))));
    when(advisorClient.getPlanningExplainer("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new PlanningExplainerReportDto(
                    PROJECT_ID,
                    "LocalAI",
                    "gemma-3-4b-it",
                    NOW,
                    "Looks within Class E limits.",
                    "Joists satisfy C24 screening.",
                    List.of("Confirm boundary height."),
                    "Hi Alex, building a small shed soon.",
                    "Informal guidance only.")));

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);
      HttpResponse<String> response = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(response.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(response.body())
          .contains("Tighten length to 3.0m")
          .contains("18mm OSB3 Sheet")
          .contains("Weekend 1 - Saturday")
          .contains("Base &amp; Floor Frame")
          .contains("Lay paving slabs square")
          .contains("Avoid heavy rain.")
          .contains("Two helpers for floor lift.")
          .contains("Hi Alex, building a small shed soon.")
          .contains("id=\"designAuditSection\" class=\"card \"")
          .contains("id=\"substitutionsSection\" class=\"card \"")
          .contains("id=\"scheduleSection\" class=\"card \"")
          .contains("id=\"planningExplainerSection\" class=\"card \"")
          .contains("id=\"visualSection\" class=\"card no-print\"")
          .contains("id=\"priceCheckSection\" class=\"card no-print\"")
          .contains("id=\"coachSection\" class=\"card no-print\"");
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
