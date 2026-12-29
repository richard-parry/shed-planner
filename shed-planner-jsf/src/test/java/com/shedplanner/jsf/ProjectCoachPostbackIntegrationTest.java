package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.io.IOException;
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
class ProjectCoachPostbackIntegrationTest {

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
  void postbackAsksAndClearsBuildCoachConversation() throws Exception {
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
                Instant.parse("2026-01-15T10:00:00Z"),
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
                true, "AIza...1234", Instant.parse("2026-01-15T10:00:00Z"), false, "", "", "AUTO"));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID)).thenReturn(Optional.empty());

    ProjectCoachConversationDto conversation =
        new ProjectCoachConversationDto(
            PROJECT_ID,
            "gemini-helium",
            "int_coach_1",
            Instant.parse("2026-01-15T10:05:00Z"),
            List.of(
                new CoachMessageDto("USER", "Use 18mm OSB?", Instant.parse("2026-01-15T10:05:00Z")),
                new CoachMessageDto(
                    "ASSISTANT",
                    "Yes, 18mm OSB3 works well on 400mm centres.",
                    Instant.parse("2026-01-15T10:05:00Z"))));

    when(projectCoachClient.getConversation("tok", PROJECT_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(conversation))
        .thenReturn(Optional.of(conversation));
    when(projectCoachClient.askQuestion(
            "tok", PROJECT_ID, new CoachQuestionRequest("Use 18mm OSB?")))
        .thenReturn(conversation);

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> planGet = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(planGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planGet.body())
          .contains("AI Shed Build Coach")
          .contains("coachForm")
          .contains("Ask Build Coach");
      String planViewState = extractMatch(VIEW_STATE_PATTERN, planGet.body(), "plan ViewState");

      // Post to /project-plan.xhtml WITHOUT ?id=... to mirror a real browser form submit.
      Map<String, String> askForm = new LinkedHashMap<>();
      askForm.put("coachForm", "coachForm");
      askForm.put("coachForm:coachProjectId", PROJECT_ID.toString());
      askForm.put("coachForm:coachQuestion", "Use 18mm OSB?");
      askForm.put("coachForm:askCoachBtn", "Ask Build Coach");
      askForm.put("jakarta.faces.ViewState", planViewState);

      HttpResponse<String> askPost = postForm(client, "/project-plan.xhtml", askForm);
      assertThat(askPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      String redirectLocation = askPost.headers().firstValue("Location").orElse("");
      assertThat(redirectLocation).contains("/project-plan.xhtml?id=" + PROJECT_ID);
      verify(projectCoachClient)
          .askQuestion("tok", PROJECT_ID, new CoachQuestionRequest("Use 18mm OSB?"));

      HttpResponse<String> planAfterAsk = get(client, redirectLocation);
      assertThat(planAfterAsk.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planAfterAsk.body())
          .contains("Yes, 18mm OSB3 works well on 400mm centres.")
          .contains("Clear Conversation");
      String viewStateAfterAsk =
          extractMatch(VIEW_STATE_PATTERN, planAfterAsk.body(), "after-ask ViewState");

      Map<String, String> clearForm = new LinkedHashMap<>();
      clearForm.put("coachForm", "coachForm");
      clearForm.put("coachForm:coachProjectId", PROJECT_ID.toString());
      clearForm.put("coachForm:coachQuestion", "");
      clearForm.put("coachForm:clearCoachBtn", "Clear Conversation");
      clearForm.put("jakarta.faces.ViewState", viewStateAfterAsk);

      HttpResponse<String> clearPost = postForm(client, "/project-plan.xhtml", clearForm);
      assertThat(clearPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      verify(projectCoachClient).clearConversation("tok", PROJECT_ID);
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
