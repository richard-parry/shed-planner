package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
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
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ProjectPlanPdfIntegrationTest {

  private static final UUID PROJECT_ID = UUID.fromString("44444444-4444-4444-4444-444444444444");
  private static final Pattern VIEW_STATE_PATTERN =
      Pattern.compile("name=\"jakarta\\.faces\\.ViewState\"[^>]*value=\"([^\"]+)\"");
  private static final Pattern LOGIN_SUBMIT_PATTERN =
      Pattern.compile("type=\"submit\"[^>]*name=\"(loginForm:[^\"]+)\"");

  @LocalServerPort private int port;

  @MockitoBean private AuthServiceClient authServiceClient;
  @MockitoBean private PlannerServiceClient plannerServiceClient;
  @MockitoBean private GeminiServiceClient geminiServiceClient;

  @Test
  void redirectsUnauthenticatedPdfRequestToLogin() throws IOException, InterruptedException {
    try (HttpClient client =
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build()) {
      HttpResponse<byte[]> response =
          client.send(
              HttpRequest.newBuilder(uri("/projects/" + PROJECT_ID + "/pdf")).GET().build(),
              HttpResponse.BodyHandlers.ofByteArray());
      assertThat(response.statusCode()).isEqualTo(HttpStatus.FOUND.value());
      assertThat(response.headers().firstValue(HttpHeaders.LOCATION).orElse(""))
          .endsWith("/login.xhtml");
    }
  }

  @Test
  void showsPrintAndPdfControlsAndDownloadsValidPdf() throws IOException, InterruptedException {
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
                "<svg viewBox='0 0 260 150'><rect x='10' y='10' width='80' height='60'/></svg>",
                "<svg viewBox='0 0 260 150'><rect x='10' y='10' width='80' height='60'/></svg>",
                List.of(),
                List.of(
                    new MaterialItemDto(
                        "Concrete Blocks",
                        new BigDecimal("12"),
                        "blocks",
                        new BigDecimal("48.00"),
                        "Merchant",
                        "Base & Floor")),
                List.of(
                    new BuildStageDto(
                        1, "Foundation", "1. Level the ground.", List.of(), List.of())),
                List.of(),
                null,
                null,
                List.of(),
                List.of()));
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(new GeminiKeyStatusDto(false, "", null, false, ""));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> planPage =
          client.send(
              HttpRequest.newBuilder(uri("/project-plan.xhtml?id=" + PROJECT_ID)).GET().build(),
              HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
      assertThat(planPage.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(planPage.body())
          .contains("Print Plan")
          .contains("window.print()")
          .contains("Download PDF")
          .contains("/projects/" + PROJECT_ID + "/pdf");

      HttpResponse<byte[]> pdfResponse =
          client.send(
              HttpRequest.newBuilder(uri("/projects/" + PROJECT_ID + "/pdf")).GET().build(),
              HttpResponse.BodyHandlers.ofByteArray());
      assertThat(pdfResponse.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(pdfResponse.headers().firstValue(HttpHeaders.CONTENT_TYPE).orElse(""))
          .startsWith("application/pdf");
      assertThat(pdfResponse.headers().firstValue(HttpHeaders.CONTENT_DISPOSITION).orElse(""))
          .contains("attachment")
          .contains("shed-plan-garden-shed.pdf");
      assertThat(pdfResponse.headers().firstValue(HttpHeaders.CACHE_CONTROL).orElse(""))
          .contains("no-store");

      try (PDDocument document = Loader.loadPDF(pdfResponse.body())) {
        assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(1);
        assertThat(new PDFTextStripper().getText(document))
            .contains("Garden Shed")
            .contains("Concrete Blocks")
            .contains("Stage 1: Foundation");
      }
    }
  }

  private void authenticate(HttpClient client) throws IOException, InterruptedException {
    HttpResponse<String> loginGet =
        client.send(
            HttpRequest.newBuilder(uri("/login.xhtml")).GET().build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    assertThat(loginGet.statusCode()).isEqualTo(HttpStatus.OK.value());
    String viewState = extractMatch(VIEW_STATE_PATTERN, loginGet.body(), "login ViewState");
    String submitName = extractMatch(LOGIN_SUBMIT_PATTERN, loginGet.body(), "login submit button");

    Map<String, String> loginForm = new LinkedHashMap<>();
    loginForm.put("loginForm", "loginForm");
    loginForm.put("loginForm:username", "alice");
    loginForm.put("loginForm:password", "secret");
    loginForm.put(submitName, "Sign In");
    loginForm.put("jakarta.faces.ViewState", viewState);

    String body =
        loginForm.entrySet().stream()
            .map(
                entry ->
                    URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "="
                        + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    HttpResponse<String> loginPost =
        client.send(
            HttpRequest.newBuilder(uri("/login.xhtml"))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                .build(),
            HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    assertThat(loginPost.statusCode()).isEqualTo(HttpStatus.FOUND.value());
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
