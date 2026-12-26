package com.shedplanner.jsf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.AuthServiceClient;
import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.LoginRequest;
import com.shedplanner.jsf.dto.PreviewCostCategoryDto;
import com.shedplanner.jsf.dto.PreviewPlanningStatusDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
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
class NewProjectWizardIntegrationTest {

  private static final UUID PROJECT_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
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
  void rendersFourStepSplitScreenWizardSwitchesRoofAndBaseViaAjaxAndCreatesProject()
      throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.listProjects("tok")).thenReturn(List.of());
    when(plannerServiceClient.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenReturn(samplePreview());
    when(plannerServiceClient.createProject(eq("tok"), any(CreateProjectRequest.class)))
        .thenReturn(
            new ProjectDetailDto(
                PROJECT_ID,
                "u1",
                "Apex Shed 2.4 × 3.0m",
                "2.4m × 3.0m Apex Roof shed on Paving Slabs",
                Instant.now(),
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

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> page = get(client, "/new-project.xhtml");
      assertThat(page.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(page.body())
          .contains("wizard-split-grid")
          .contains("Style &amp; Base")
          .contains("Size &amp; Orientation")
          .contains("Openings")
          .contains("Materials &amp; Planning")
          .contains("Garden Storage")
          .contains("Workshop")
          .contains("Bike Shed")
          .contains("Garden Office")
          .contains("Metres")
          .contains("Feet &amp; Inches")
          .contains("Millimetres")
          .contains("6×4 ft")
          .contains("14×10 ft")
          .contains("Advanced Framing Options")
          .contains("£1,145.00")
          .contains("UK Planning: Off")
          .contains("3D Model")
          .contains("Floor / Framing")
          .contains("Framing X-Ray")
          .contains("Lift Roof")
          .contains("Open Door")
          .contains("1.75m Scale")
          .contains("wizardGeometryPayload")
          .contains("data:image/svg+xml;base64,")
          .contains("Apex Shed 2.4 × 3.0m");

      // Self-contained Three.js assets serve with HTTP 200
      HttpResponse<String> viewerJs = get(client, "/js/shed-3d-viewer.js");
      assertThat(viewerJs.statusCode()).isEqualTo(HttpStatus.OK.value());
      HttpResponse<String> threeJs =
          get(client, "/webjars/three/0.167.1/build/three.module.min.js");
      assertThat(threeJs.statusCode()).isEqualTo(HttpStatus.OK.value());

      String viewState = extractMatch(VIEW_STATE_PATTERN, page.body(), "wizard ViewState");

      // Verify rendered Roof Type & Base Material card links emit valid JSF AJAX client IDs
      String barnCardId = extractOptionCardId(page.body(), "Barn (Gambrel)");
      assertThat(page.body())
          .contains("createProjectForm:wizardStepsBody")
          .contains("createProjectForm:livePreviewWorkspace");

      // Click Roof Type card ("Barn (Gambrel)") via real partial/ajax request (wire format has no
      // leading ':')
      Map<String, String> roofAjax =
          baseWizardAjax(
              viewState,
              barnCardId,
              "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
              "Apex Roof",
              "Paving Slabs");
      HttpResponse<String> roofResp = postAjax(client, "/new-project.xhtml", roofAjax);
      assertThat(roofResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(roofResp.body())
          .doesNotContain("<error>")
          .contains("id=\"createProjectForm:roofType\"")
          .contains("value=\"Barn (Gambrel)\"");

      // Click Base Material card ("Poured Concrete") via real partial/ajax request
      String concreteCardId = extractOptionCardId(page.body(), "Poured Concrete");
      Map<String, String> baseAjax =
          baseWizardAjax(
              viewState,
              concreteCardId,
              "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
              "Barn (Gambrel)",
              "Paving Slabs");
      HttpResponse<String> baseResp = postAjax(client, "/new-project.xhtml", baseAjax);
      assertThat(baseResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(baseResp.body())
          .doesNotContain("<error>")
          .contains("id=\"createProjectForm:baseMaterial\"")
          .contains("value=\"Poured Concrete\"");

      ArgumentCaptor<ProjectPreviewRequest> previewCaptor =
          ArgumentCaptor.forClass(ProjectPreviewRequest.class);
      verify(plannerServiceClient, atLeastOnce())
          .previewProject(eq("tok"), previewCaptor.capture());
      assertThat(previewCaptor.getAllValues())
          .anyMatch(
              req ->
                  req.parameters()
                      .contains(new ProjectParameterDto("roof_type", "Barn (Gambrel)", "")))
          .anyMatch(
              req ->
                  req.parameters()
                      .contains(new ProjectParameterDto("base_material", "Poured Concrete", "")));

      // Navigate to Step 4 via AJAX and verify submit button renders without error
      Map<String, String> step4Ajax =
          baseWizardAjax(
              viewState,
              "createProjectForm:stepTab4",
              "createProjectForm:wizardStepsBar createProjectForm:wizardStepsBody createProjectForm:wizardFooter",
              "Barn (Gambrel)",
              "Poured Concrete");
      HttpResponse<String> step4Resp = postAjax(client, "/new-project.xhtml", step4Ajax);
      assertThat(step4Resp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(step4Resp.body()).doesNotContain("<error>").contains("submitProjectBtn");

      // Submit Create Project from Step 4 with canonical metres
      Map<String, String> createForm = new LinkedHashMap<>();
      createForm.put("createProjectForm", "createProjectForm");
      createForm.put("createProjectForm:width", "2.4");
      createForm.put("createProjectForm:length", "3.0");
      createForm.put("createProjectForm:height", "2.2");
      createForm.put("createProjectForm:roofType", "Barn (Gambrel)");
      createForm.put("createProjectForm:baseMaterial", "Poured Concrete");
      createForm.put("createProjectForm:name", "My Wizard Shed");
      createForm.put("createProjectForm:description", "Built from wizard");
      createForm.put("createProjectForm:submitProjectBtn", "Create Project");
      createForm.put("jakarta.faces.ViewState", viewState);

      HttpResponse<String> createResp = postForm(client, "/new-project.xhtml", createForm);
      assertThat(createResp.statusCode()).isEqualTo(HttpStatus.FOUND.value());

      ArgumentCaptor<CreateProjectRequest> captor =
          ArgumentCaptor.forClass(CreateProjectRequest.class);
      verify(plannerServiceClient).createProject(eq("tok"), captor.capture());
      assertThat(captor.getValue().name()).isEqualTo("My Wizard Shed");
      assertThat(captor.getValue().parameters())
          .contains(
              new ProjectParameterDto("width", "2.4", "m"),
              new ProjectParameterDto("length", "3.0", "m"),
              new ProjectParameterDto("height", "2.2", "m"),
              new ProjectParameterDto("roof_type", "Barn (Gambrel)", ""),
              new ProjectParameterDto("base_material", "Poured Concrete", ""));
    }
  }

  @Test
  void editModeAllowsAmendingRoofTypeAndBaseMaterialViaAjaxAndSaving() throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.listProjects("tok")).thenReturn(List.of());
    when(plannerServiceClient.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenReturn(samplePreview());
    ProjectDetailDto existing =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "Existing Apex Shed",
            "Original desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(
                new ProjectParameterDto("width", "2.4", "m"),
                new ProjectParameterDto("length", "3.0", "m"),
                new ProjectParameterDto("height", "2.2", "m"),
                new ProjectParameterDto("roof_type", "Apex Roof", ""),
                new ProjectParameterDto("base_material", "Paving Slabs", "")),
            List.of(),
            List.of(),
            List.of(),
            null,
            null,
            List.of(),
            List.of());
    when(plannerServiceClient.getProject("tok", PROJECT_ID)).thenReturn(existing);
    when(plannerServiceClient.updateProject(
            eq("tok"), eq(PROJECT_ID), any(CreateProjectRequest.class)))
        .thenReturn(existing);

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> editPage = get(client, "/new-project.xhtml?editId=" + PROJECT_ID);
      assertThat(editPage.statusCode()).isEqualTo(HttpStatus.OK.value());
      String viewState = extractMatch(VIEW_STATE_PATTERN, editPage.body(), "edit ViewState");

      // Amend roof type to Pent Roof via AJAX
      String pentCardId = extractOptionCardId(editPage.body(), "Pent Roof");
      HttpResponse<String> roofResp =
          postAjax(
              client,
              "/new-project.xhtml",
              baseWizardAjax(
                  viewState,
                  pentCardId,
                  "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
                  "Apex Roof",
                  "Paving Slabs"));
      assertThat(roofResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(roofResp.body()).doesNotContain("<error>").contains("value=\"Pent Roof\"");

      // Amend base material to Ground Screws via AJAX
      String screwCardId = extractOptionCardId(editPage.body(), "Ground Screws");
      HttpResponse<String> baseResp =
          postAjax(
              client,
              "/new-project.xhtml",
              baseWizardAjax(
                  viewState,
                  screwCardId,
                  "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
                  "Pent Roof",
                  "Paving Slabs"));
      assertThat(baseResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(baseResp.body()).doesNotContain("<error>").contains("value=\"Ground Screws\"");

      // Save updated project
      Map<String, String> saveForm = new LinkedHashMap<>();
      saveForm.put("createProjectForm", "createProjectForm");
      saveForm.put("createProjectForm:editId", PROJECT_ID.toString());
      saveForm.put("createProjectForm:width", "2.4");
      saveForm.put("createProjectForm:length", "3.0");
      saveForm.put("createProjectForm:height", "2.2");
      saveForm.put("createProjectForm:roofType", "Pent Roof");
      saveForm.put("createProjectForm:baseMaterial", "Ground Screws");
      saveForm.put("createProjectForm:name", "Existing Apex Shed");
      saveForm.put("createProjectForm:description", "Original desc");
      saveForm.put("createProjectForm:submitProjectBtn", "Save Changes");
      saveForm.put("jakarta.faces.ViewState", viewState);

      HttpResponse<String> saveResp = postForm(client, "/new-project.xhtml", saveForm);
      assertThat(saveResp.statusCode()).isEqualTo(HttpStatus.FOUND.value());

      ArgumentCaptor<CreateProjectRequest> captor =
          ArgumentCaptor.forClass(CreateProjectRequest.class);
      verify(plannerServiceClient).updateProject(eq("tok"), eq(PROJECT_ID), captor.capture());
      assertThat(captor.getValue().parameters())
          .contains(
              new ProjectParameterDto("roof_type", "Pent Roof", ""),
              new ProjectParameterDto("base_material", "Ground Screws", ""));
    }
  }

  @Test
  void togglesDoubleDoorOptionWhenDoorMovesBetweenNarrowAndWideWall() throws Exception {
    when(authServiceClient.login(any(LoginRequest.class)))
        .thenReturn(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.listProjects("tok")).thenReturn(List.of());
    when(plannerServiceClient.previewProject(eq("tok"), any(ProjectPreviewRequest.class)))
        .thenReturn(samplePreview());

    try (HttpClient client =
        HttpClient.newBuilder()
            .cookieHandler(new CookieManager())
            .followRedirects(HttpClient.Redirect.NEVER)
            .build()) {
      authenticate(client);

      HttpResponse<String> page = get(client, "/new-project.xhtml");
      assertThat(page.statusCode()).isEqualTo(HttpStatus.OK.value());
      String viewState = extractMatch(VIEW_STATE_PATTERN, page.body(), "wizard ViewState");

      // Shrink to 8x6 ft (1.83 x 2.44m) via AJAX; Front Center (1.83m) cannot fit double door
      Map<String, String> narrowAjax =
          baseWizardAjax(
              viewState,
              "createProjectForm:doorPlacement",
              "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
              "Apex Roof",
              "Paving Slabs");
      narrowAjax.put("jakarta.faces.behavior.event", "change");
      narrowAjax.put("jakarta.faces.partial.event", "change");
      narrowAjax.put("createProjectForm:width", "1.83");
      narrowAjax.put("createProjectForm:length", "2.44");
      narrowAjax.put("createProjectForm:doorPlacement", "Front Center");
      HttpResponse<String> narrowResp = postAjax(client, "/new-project.xhtml", narrowAjax);
      assertThat(narrowResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(narrowResp.body())
          .doesNotContain("<error>")
          .contains("Single Door")
          .contains("Stable Door")
          .doesNotContain("value=\"Double Doors\"")
          .contains("Double Doors require a &gt;= 2.1m wall");

      // Move door to Left Side (2.44m >= 2.1m) -> Double Doors option appears!
      Map<String, String> wideAjax =
          baseWizardAjax(
              viewState,
              "createProjectForm:doorPlacement",
              "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
              "Apex Roof",
              "Paving Slabs");
      wideAjax.put("jakarta.faces.behavior.event", "change");
      wideAjax.put("jakarta.faces.partial.event", "change");
      wideAjax.put("createProjectForm:width", "1.83");
      wideAjax.put("createProjectForm:length", "2.44");
      wideAjax.put("createProjectForm:doorPlacement", "Left Side");
      HttpResponse<String> wideResp = postAjax(client, "/new-project.xhtml", wideAjax);
      assertThat(wideResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(wideResp.body())
          .doesNotContain("<error>")
          .contains("id=\"createProjectForm:doorType\"")
          .contains("value=\"Double Doors\"");

      // Select Double Doors -> sends door_type=Double Doors in preview request
      Map<String, String> doubleAjax =
          baseWizardAjax(
              viewState,
              "createProjectForm:doorType",
              "createProjectForm:wizardStepsBody createProjectForm:livePreviewWorkspace",
              "Apex Roof",
              "Paving Slabs");
      doubleAjax.put("jakarta.faces.behavior.event", "change");
      doubleAjax.put("jakarta.faces.partial.event", "change");
      doubleAjax.put("createProjectForm:width", "1.83");
      doubleAjax.put("createProjectForm:length", "2.44");
      doubleAjax.put("createProjectForm:doorPlacement", "Left Side");
      doubleAjax.put("createProjectForm:doorType", "Double Doors");
      HttpResponse<String> doubleResp = postAjax(client, "/new-project.xhtml", doubleAjax);
      assertThat(doubleResp.statusCode()).isEqualTo(HttpStatus.OK.value());
      assertThat(doubleResp.body()).doesNotContain("<error>");

      ArgumentCaptor<ProjectPreviewRequest> previewCaptor =
          ArgumentCaptor.forClass(ProjectPreviewRequest.class);
      verify(plannerServiceClient, atLeastOnce())
          .previewProject(eq("tok"), previewCaptor.capture());
      assertThat(previewCaptor.getAllValues())
          .anyMatch(
              req ->
                  req.parameters()
                      .contains(new ProjectParameterDto("door_type", "Double Doors", "")));
    }
  }

  private static ProjectPreviewDto samplePreview() {
    return new ProjectPreviewDto(
        "<svg viewBox='0 0 280 178'><text>Front</text></svg>",
        "<svg viewBox='0 0 280 178'><text>Side</text></svg>",
        "<svg viewBox='0 0 280 154'><text>Floor</text></svg>",
        2.4,
        3.0,
        7.2,
        2.2,
        2.69,
        22.0,
        "Apex Roof · 22.0° dual pitch",
        new BigDecimal("1145.00"),
        List.of(
            new PreviewCostCategoryDto("Foundation & Base", new BigDecimal("210.00")),
            new PreviewCostCategoryDto("Floor & Decking", new BigDecimal("195.00")),
            new PreviewCostCategoryDto("Walls & Openings", new BigDecimal("305.00")),
            new PreviewCostCategoryDto("Roof & Weatherproofing", new BigDecimal("270.00")),
            new PreviewCostCategoryDto("Cladding & Fixings", new BigDecimal("165.00"))),
        new PreviewPlanningStatusDto(false, "DISABLED", "NOT_CHECKED", "Not enabled"));
  }

  private static Map<String, String> baseWizardAjax(
      String viewState, String sourceId, String renderIds, String roofType, String baseMaterial) {
    Map<String, String> fields = new LinkedHashMap<>();
    fields.put("createProjectForm", "createProjectForm");
    fields.put("jakarta.faces.partial.ajax", "true");
    fields.put("jakarta.faces.source", sourceId);
    fields.put("jakarta.faces.partial.execute", "createProjectForm");
    fields.put("jakarta.faces.partial.render", renderIds);
    fields.put(sourceId, sourceId);
    fields.put("createProjectForm:width", "2.4");
    fields.put("createProjectForm:length", "3.0");
    fields.put("createProjectForm:height", "2.2");
    fields.put("createProjectForm:roofType", roofType);
    fields.put("createProjectForm:baseMaterial", baseMaterial);
    fields.put("createProjectForm:name", "Apex Shed 2.4 × 3.0m");
    fields.put("createProjectForm:description", "2.4m × 3.0m Apex Roof shed on Paving Slabs");
    fields.put("jakarta.faces.ViewState", viewState);
    return fields;
  }

  private static String extractOptionCardId(String html, String optionLabel) {
    String quotedLabel = Pattern.quote(optionLabel);
    Pattern cardPattern =
        Pattern.compile(
            "<a[^>]*id=\"([^\"]+)\"[^>]*class=\"option-card[^\"]*\"[^>]*>(?:(?!</a>).)*?<span class=\"option-card-title\">"
                + quotedLabel
                + "</span>",
            Pattern.DOTALL);
    Matcher matcher = cardPattern.matcher(html);
    assertThat(matcher.find()).as("Expected option card link for %s", optionLabel).isTrue();
    return matcher.group(1);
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
    String body = encodeFields(fields);
    HttpRequest request =
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/x-www-form-urlencoded")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private HttpResponse<String> postAjax(HttpClient client, String path, Map<String, String> fields)
      throws IOException, InterruptedException {
    String body = encodeFields(fields);
    HttpRequest request =
        HttpRequest.newBuilder(uri(path))
            .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
            .header("Faces-Request", "partial/ajax")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    return client.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
  }

  private static String encodeFields(Map<String, String> fields) {
    return fields.entrySet().stream()
        .map(
            entry ->
                URLEncoder.encode(entry.getKey(), StandardCharsets.UTF_8)
                    + "="
                    + URLEncoder.encode(entry.getValue(), StandardCharsets.UTF_8))
        .collect(Collectors.joining("&"));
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
