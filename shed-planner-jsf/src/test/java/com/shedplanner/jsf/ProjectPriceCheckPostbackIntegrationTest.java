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
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.MaterialPriceComparisonDto;
import com.shedplanner.jsf.dto.PriceCitationDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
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
class ProjectPriceCheckPostbackIntegrationTest {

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
  void postbackRunsAndClearsLivePriceCheck() throws Exception {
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
                List.of(
                    new MaterialItemDto(
                        "Pressure-Treated Timber",
                        new BigDecimal("10"),
                        "lengths",
                        new BigDecimal("100.00"),
                        "Local Timber",
                        "Wall Framing")),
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

    ProjectPriceCheckDto priceCheck =
        new ProjectPriceCheckDto(
            PROJECT_ID,
            "South East UK",
            "gemini-helium",
            "Live UK pricing is slightly higher than static.",
            new BigDecimal("100.00"),
            new BigDecimal("115.00"),
            new BigDecimal("15.00"),
            Instant.parse("2026-01-15T10:05:00Z"),
            List.of(
                new MaterialPriceComparisonDto(
                    "Pressure-Treated Timber",
                    new BigDecimal("10"),
                    "lengths",
                    new BigDecimal("100.00"),
                    "Local Timber",
                    new BigDecimal("11.50"),
                    new BigDecimal("115.00"),
                    new BigDecimal("15.00"),
                    "Wickes",
                    "https://www.wickes.co.uk/timber",
                    "2.4m inc VAT")),
            List.of(new PriceCitationDto("Wickes Timber", "https://www.wickes.co.uk/timber")),
            List.of("Wickes treated timber UK"));

    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID))
        .thenReturn(Optional.empty())
        .thenReturn(Optional.of(priceCheck))
        .thenReturn(Optional.of(priceCheck));
    when(geminiServiceClient.runProjectPriceCheck(
            "tok", PROJECT_ID, new CheckPricesRequest("South East UK")))
        .thenReturn(priceCheck);

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> planGet = get(client, "/project-plan.xhtml?id=" + PROJECT_ID);
      assertThat(planGet.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planGet.body())
          .contains("Live UK Material Price Check")
          .contains("priceCheckForm")
          .contains("Check Live UK Prices");
      String planViewState = extractMatch(VIEW_STATE_PATTERN, planGet.body(), "plan ViewState");

      // Post to /project-plan.xhtml WITHOUT ?id=... to mirror a real browser form submit.
      Map<String, String> runForm = new LinkedHashMap<>();
      runForm.put("priceCheckForm", "priceCheckForm");
      runForm.put("priceCheckForm:priceCheckProjectId", PROJECT_ID.toString());
      runForm.put("priceCheckForm:priceRegion", "South East UK");
      runForm.put("priceCheckForm:runPriceCheckBtn", "Check Live UK Prices");
      runForm.put("jakarta.faces.ViewState", planViewState);

      HttpResponse<String> runPost = postForm(client, "/project-plan.xhtml", runForm);
      assertThat(runPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      String redirectLocation = runPost.headers().firstValue("Location").orElse("");
      assertThat(redirectLocation).contains("/project-plan.xhtml?id=" + PROJECT_ID);
      verify(geminiServiceClient)
          .runProjectPriceCheck("tok", PROJECT_ID, new CheckPricesRequest("South East UK"));

      HttpResponse<String> planAfterRun = get(client, redirectLocation);
      assertThat(planAfterRun.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planAfterRun.body())
          .contains("Live UK pricing is slightly higher than static.")
          .contains("115.00")
          .contains("+£15.00")
          .contains("price-sources-block no-print")
          .contains("<details class=\"price-sources-details\">")
          .contains("Sources &amp; Citations")
          .contains("https://www.wickes.co.uk/timber")
          .contains("Wickes Timber")
          .contains("Wickes treated timber UK")
          .contains("Clear Live Prices");
      String viewStateAfterRun =
          extractMatch(VIEW_STATE_PATTERN, planAfterRun.body(), "after-run ViewState");

      Map<String, String> deleteForm = new LinkedHashMap<>();
      deleteForm.put("priceCheckForm", "priceCheckForm");
      deleteForm.put("priceCheckForm:priceCheckProjectId", PROJECT_ID.toString());
      deleteForm.put("priceCheckForm:priceRegion", "South East UK");
      deleteForm.put("priceCheckForm:deletePriceCheckBtn", "Clear Live Prices");
      deleteForm.put("jakarta.faces.ViewState", viewStateAfterRun);

      HttpResponse<String> deletePost = postForm(client, "/project-plan.xhtml", deleteForm);
      assertThat(deletePost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      verify(geminiServiceClient).deleteProjectPriceCheck("tok", PROJECT_ID);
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
