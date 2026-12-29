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
import com.shedplanner.jsf.dto.BuildStageDto;
import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.DesignAuditFindingDto;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.MaterialPriceComparisonDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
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
  @MockitoBean private ProjectAiAdvisorClient advisorClient;
  @MockitoBean private ProjectCoachClient coachClient;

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
                List.of(new ProjectParameterDto("Width", "3.0", "m")),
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
                List.of(
                    new StockCuttingBarDto(
                        "Stage 2: Floor",
                        "47x100mm (2x4) C24",
                        3600,
                        2,
                        List.of(
                            new StockCutSegmentDto("1906mm", 1906, false),
                            new StockCutSegmentDto("Noggin 353mm", 353, true)),
                        1341,
                        37.3))));
    Instant now = Instant.parse("2026-01-15T10:00:00Z");
    when(geminiServiceClient.getKeyStatus("tok"))
        .thenReturn(
            new GeminiKeyStatusDto(
                true, "AIza...1234", now, true, "flux.1-dev-ggml", "gemma-3-4b-it", "AUTO"));
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID)).thenReturn(Optional.empty());
    when(advisorClient.getDesignAudit("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new DesignAuditReportDto(
                    PROJECT_ID,
                    "LocalAI",
                    "gemma-3-4b-it",
                    now,
                    "SOLID",
                    "Audit summary text.",
                    new BigDecimal("20.00"),
                    List.of(
                        new DesignAuditFindingDto(
                            "COST",
                            "LOW",
                            "Bundle delivery",
                            "Saves courier fees",
                            "Order together",
                            "Saves £20")))));
    when(geminiServiceClient.getProjectPriceCheck("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new ProjectPriceCheckDto(
                    PROJECT_ID,
                    "UK",
                    "gemini-helium",
                    "Live prices checked.",
                    new BigDecimal("48.00"),
                    new BigDecimal("52.00"),
                    new BigDecimal("4.00"),
                    now,
                    List.of(
                        new MaterialPriceComparisonDto(
                            "Concrete Blocks",
                            new BigDecimal("12"),
                            "blocks",
                            new BigDecimal("48.00"),
                            "Merchant",
                            new BigDecimal("4.33"),
                            new BigDecimal("52.00"),
                            new BigDecimal("4.00"),
                            "Selco",
                            "https://www.selco.co.uk",
                            "Inc VAT")),
                    List.of(),
                    List.of())));
    when(advisorClient.getMaterialSubstitutions("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new MaterialSubstitutionReportDto(
                    PROJECT_ID,
                    "LOWEST_COST",
                    "LocalAI",
                    "gemma-3-4b-it",
                    now,
                    "Substitution summary.",
                    new BigDecimal("100.00"),
                    new BigDecimal("-10.00"),
                    List.of(
                        new MaterialSubstitutionOptionDto(
                            "Old Item",
                            "New OSB3 Sheet",
                            "Travis Perkins",
                            "CHEAPER",
                            new BigDecimal("-10.00"),
                            "Cheaper",
                            "Thinner",
                            "Good fit")))));
    when(advisorClient.getPlanningExplainer("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new PlanningExplainerReportDto(
                    PROJECT_ID,
                    "Gemini",
                    "gemini-helium",
                    now,
                    "Within Class E.",
                    "Joists pass C24.",
                    List.of("Double check boundary."),
                    "Hello neighbour, building soon.",
                    "Informal only.")));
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
                    now,
                    2,
                    12,
                    "Weekend schedule summary.",
                    List.of("Order early"),
                    List.of(
                        new BuildScheduleSessionDto(
                            1,
                            "Weekend 1 - Sat",
                            "Foundations",
                            6,
                            List.of("Lay slabs"),
                            true,
                            "Dry day",
                            false,
                            "Spirit level")))));
    when(coachClient.getConversation("tok", PROJECT_ID))
        .thenReturn(
            Optional.of(
                new ProjectCoachConversationDto(
                    PROJECT_ID,
                    "gemini-helium",
                    "int_1",
                    now,
                    List.of(
                        new CoachMessageDto("USER", "Any damp proof advice?", now),
                        new CoachMessageDto("ASSISTANT", "Use a DPM membrane.", now)))));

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
          .contains("/projects/" + PROJECT_ID + "/pdf")
          .contains("id=\"visualSection\" class=\"card no-print\"")
          .contains("id=\"designAuditSection\" class=\"card \"")
          .contains("id=\"priceCheckSection\" class=\"card \"")
          .contains("id=\"substitutionsSection\" class=\"card \"")
          .contains("id=\"planningExplainerSection\" class=\"card \"")
          .contains("id=\"scheduleSection\" class=\"card \"")
          .contains("id=\"coachSection\" class=\"card \"")
          .contains("visualProviderOverride")
          .contains("designAuditProviderOverride")
          .contains("substitutionsProviderOverride")
          .contains("explainerProviderOverride")
          .contains("scheduleProviderOverride")
          .contains("coachProviderOverride")
          .doesNotContain("Project Parameters");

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
        assertThat(document.getNumberOfPages()).isGreaterThanOrEqualTo(4);
        String pdfText = new PDFTextStripper().getText(document);
        assertThat(pdfText)
            .contains("Garden Shed")
            .contains("Concrete Blocks")
            .contains("Stock-Length Cutting & Nesting Plan")
            .contains("3.6m stock")
            .contains("1906mm")
            .contains("Stage 1: Foundation")
            .contains("Audit summary text.")
            .contains("Live prices checked.")
            .contains("New OSB3 Sheet")
            .contains("Hello neighbour, building soon.")
            .contains("Weekend 1 - Sat")
            .contains("Use a DPM membrane.")
            .doesNotContain("Project Parameters");
        assertThat(pdfText.indexOf("Materials Required"))
            .isGreaterThan(0)
            .isLessThan(pdfText.indexOf("Catalog Material Substitution Advisor"));
        assertThat(pdfText.indexOf("Catalog Material Substitution Advisor"))
            .isLessThan(pdfText.indexOf("AI Design & Cost-Optimization Audit"));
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
