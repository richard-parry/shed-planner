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
import com.shedplanner.jsf.dto.ChecklistItemDto;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.ProjectVisualViewDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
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
class ProjectVisualPostbackIntegrationTest {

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
  void postbackGeneratesAndRemovesVisualAndDeletesApiKey() throws Exception {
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
                new UkPlanningAssessmentDto(
                    true,
                    "LIKELY_PERMITTED_DEVELOPMENT",
                    "Likely Permitted Development (No Planning Permission Needed)",
                    "All Class E checks passed.",
                    2.61,
                    2.2,
                    6.0,
                    List.of(
                        new PlanningRuleCheckDto(
                            "Eaves Height Limit", "PASS", "Max 2.50m", "2.20m OK")),
                    List.of("England GPDO 2015 note")),
                new DiyChecklistDto(
                    List.of(
                        new ChecklistItemDto(
                            "ppe_eyes_ears", "PPE", "Safety glasses", "Wear always", true, true)),
                    List.of(
                        new ChecklistItemDto(
                            "base_diagonals",
                            "Base",
                            "Check diagonals",
                            "Within 5mm",
                            true,
                            false)),
                    List.of(
                        new ChecklistItemDto(
                            "roof_birdsmouth_depth",
                            "Roof",
                            "Check birdsmouth",
                            "Max 1/3 depth",
                            true,
                            false)),
                    List.of(
                        new ChecklistItemDto(
                            "cost_timber_merchant",
                            "Cost",
                            "Timber merchant",
                            "Save 20-35%",
                            false,
                            false))),
                List.of(),
                List.of()));
    when(plannerServiceClient.updateChecklistItem(
            "tok", PROJECT_ID, new UpdateChecklistItemRequest("base_diagonals", true)))
        .thenReturn(
            new DiyChecklistDto(
                List.of(
                    new ChecklistItemDto(
                        "ppe_eyes_ears", "PPE", "Safety glasses", "Wear always", true, true)),
                List.of(
                    new ChecklistItemDto(
                        "base_diagonals", "Base", "Check diagonals", "Within 5mm", true, true)),
                List.of(),
                List.of()));
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                true,
                "AIza...1234",
                Instant.parse("2026-01-15T10:00:00Z"),
                true,
                "flux.1-dev-ggml",
                "gemma-3-4b-it",
                "AUTO"));
    ProjectVisualDto visual =
        new ProjectVisualDto(
            PROJECT_ID,
            "image/png",
            "iVBORw0KGgo=",
            "Sunny lawn",
            "4:3",
            "gemini-nano-banana-2.1",
            Instant.parse("2026-01-15T10:00:00Z"),
            List.of(
                new ProjectVisualViewDto(
                    "exterior_front_angle",
                    "Front Three-Quarter Exterior",
                    "EXTERIOR",
                    "image/png",
                    "iVBORw0KGgo="),
                new ProjectVisualViewDto(
                    "exterior_rear_side",
                    "Rear & Opposite Side Exterior",
                    "EXTERIOR",
                    "image/png",
                    "cmVhcg=="),
                new ProjectVisualViewDto(
                    "interior_from_door",
                    "Interior View (From Entrance)",
                    "INTERIOR",
                    "image/png",
                    "aW50MQ=="),
                new ProjectVisualViewDto(
                    "interior_toward_door",
                    "Interior View (Looking Toward Door)",
                    "INTERIOR",
                    "image/png",
                    "aW50Mg==")));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(visual))
        .thenReturn(Optional.of(visual))
        .thenReturn(Optional.empty());
    when(geminiServiceClient.generateProjectVisual(
            "tok", PROJECT_ID, new GenerateVisualRequest("Sunny lawn", "4:3")))
        .thenReturn(visual);

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> planGet = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(planGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planGet.body())
          .contains("visualForm")
          .contains("Generate Concept Visual")
          .contains("UK Planning Permission Assessment (Class E)")
          .contains("DIY Build Checklist")
          .contains("Safety glasses")
          .contains("checked=\"checked\"")
          .contains("checklist-item-done")
          .contains("1 / 4 completed")
          .contains("checklistForm");
      String planViewState = extractMatch(VIEW_STATE_PATTERN, planGet.body(), "plan ViewState");

      // Post checklistForm to /project-plan.xhtml WITHOUT ?id=... to mirror a real browser toggle.
      Map<String, String> checklistForm = new LinkedHashMap<>();
      checklistForm.put("checklistForm", "checklistForm");
      checklistForm.put("checklistForm:checklistProjectId", PROJECT_ID.toString());
      checklistForm.put("checklistForm:checklistItemKey", "base_diagonals");
      checklistForm.put("checklistForm:checklistCompleted", "true");
      checklistForm.put("checklistForm:toggleChecklistBtn", "Save");
      checklistForm.put("jakarta.faces.ViewState", planViewState);

      HttpResponse<String> checklistPost = postForm(client, "/project-plan.xhtml", checklistForm);
      assertThat(checklistPost.statusCode()).isEqualTo(HttpStatus.OK.value());
      verify(plannerServiceClient)
          .updateChecklistItem(
              "tok", PROJECT_ID, new UpdateChecklistItemRequest("base_diagonals", true));
      assertThat(checklistPost.body()).contains("2 / 2 completed");
      String viewStateAfterChecklist =
          extractMatch(VIEW_STATE_PATTERN, checklistPost.body(), "after-checklist ViewState");

      // Post to /project-plan.xhtml WITHOUT ?id=... to mirror a real browser form submit.
      Map<String, String> generateForm = new LinkedHashMap<>();
      generateForm.put("visualForm", "visualForm");
      generateForm.put("visualForm:visualProjectId", PROJECT_ID.toString());
      generateForm.put("visualForm:settingNote", "Sunny lawn");
      generateForm.put("visualForm:aspectRatio", "4:3");
      generateForm.put("visualForm:generateVisualBtn", "Generate Concept Visual");
      generateForm.put("jakarta.faces.ViewState", viewStateAfterChecklist);

      HttpResponse<String> generatePost = postForm(client, "/project-plan.xhtml", generateForm);
      assertThat(generatePost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      String redirectLocation = generatePost.headers().firstValue("Location").orElse("");
      assertThat(redirectLocation).contains("/project-plan.xhtml?id=" + PROJECT_ID);
      verify(geminiServiceClient)
          .generateProjectVisual("tok", PROJECT_ID, new GenerateVisualRequest("Sunny lawn", "4:3"));

      HttpResponse<String> planAfterGenerate = get(client, redirectLocation);
      assertThat(planAfterGenerate.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planAfterGenerate.body())
          .contains("Garden Shed")
          .contains("Exterior Angles")
          .contains("Interior Views")
          .contains("Front Three-Quarter Exterior")
          .contains("Interior View (From Entrance)")
          .contains("data:image/png;base64,iVBORw0KGgo=")
          .contains("data:image/png;base64,cmVhcg==")
          .contains("data:image/png;base64,aW50MQ==")
          .contains("data:image/png;base64,aW50Mg==")
          .contains("Remove Visual");
      String viewStateAfterGenerate =
          extractMatch(VIEW_STATE_PATTERN, planAfterGenerate.body(), "after-generate ViewState");

      Map<String, String> deleteVisualForm = new LinkedHashMap<>();
      deleteVisualForm.put("visualForm", "visualForm");
      deleteVisualForm.put("visualForm:visualProjectId", PROJECT_ID.toString());
      deleteVisualForm.put("visualForm:settingNote", "");
      deleteVisualForm.put("visualForm:aspectRatio", "16:9");
      deleteVisualForm.put("visualForm:deleteVisualBtn", "Remove Visual");
      deleteVisualForm.put("jakarta.faces.ViewState", viewStateAfterGenerate);

      HttpResponse<String> deleteVisualPost =
          postForm(client, "/project-plan.xhtml", deleteVisualForm);
      assertThat(deleteVisualPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      verify(geminiServiceClient).deleteProjectVisual("tok", PROJECT_ID);

      HttpResponse<String> settingsGet = get(client, "/gemini-settings.xhtml");
      assertThat(settingsGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(settingsGet.body()).contains("Remove Key");
      String settingsViewState =
          extractMatch(VIEW_STATE_PATTERN, settingsGet.body(), "settings ViewState");

      Map<String, String> deleteKeyForm = new LinkedHashMap<>();
      deleteKeyForm.put("geminiKeyForm", "geminiKeyForm");
      deleteKeyForm.put("geminiKeyForm:apiKey", "");
      deleteKeyForm.put("geminiKeyForm:deleteKeyBtn", "Remove Key");
      deleteKeyForm.put("jakarta.faces.ViewState", settingsViewState);

      HttpResponse<String> deleteKeyPost =
          postForm(client, "/gemini-settings.xhtml", deleteKeyForm);
      assertThat(deleteKeyPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      assertThat(deleteKeyPost.headers().firstValue("Location").orElse(""))
          .contains("/gemini-settings.xhtml");
      verify(geminiServiceClient).deleteApiKey("tok");

      // Verify LocalAI fallback renders visualForm and notice when no Gemini key is configured
      when(geminiServiceClient.getKeyStatus("tok"))
          .thenReturn(
              new GeminiKeyStatusDto(
                  false, "", null, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));
      when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());
      HttpResponse<String> fallbackPlanGet = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(fallbackPlanGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(fallbackPlanGet.body())
          .contains("LocalAI Active")
          .contains("flux.1-dev-ggml")
          .contains("visualForm")
          .contains("Generate Concept Visual");

      HttpResponse<String> fallbackSettingsGet = get(client, "/gemini-settings.xhtml");
      assertThat(fallbackSettingsGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(fallbackSettingsGet.body())
          .contains("LocalAI fallback enabled")
          .contains("flux.1-dev-ggml");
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
