package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

class ProjectPlanPdfControllerTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();
  private static final byte[] PDF_BYTES = new byte[] {'%', 'P', 'D', 'F'};

  private PlannerServiceClient plannerServiceClient;
  private GeminiServiceClient geminiServiceClient;
  private UserSessionBean userSession;
  private ProjectPlanPdfRenderer pdfRenderer;
  private ProjectPlanPdfController controller;

  @BeforeEach
  void setUp() {
    plannerServiceClient = mock(PlannerServiceClient.class);
    geminiServiceClient = mock(GeminiServiceClient.class);
    userSession = new UserSessionBean("admin");
    pdfRenderer = mock(ProjectPlanPdfRenderer.class);
    controller =
        new ProjectPlanPdfController(
            plannerServiceClient, geminiServiceClient, userSession, pdfRenderer);
  }

  @Test
  void redirectsWhenUnauthenticated() {
    ResponseEntity<byte[]> response = controller.downloadProjectPlanPdf(PROJECT_ID.toString());

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FOUND);
    assertThat(response.getHeaders().getLocation()).hasToString("/login.xhtml");
  }

  @Test
  void returnsBadRequestForInvalidProjectId() {
    userSession.login(new AuthResponse("tok", "u1", "alice"));

    assertThat(controller.downloadProjectPlanPdf("not-a-uuid").getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(controller.downloadProjectPlanPdf("   ").getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(controller.downloadProjectPlanPdf(null).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void mapsRemoteServiceErrors() {
    userSession.login(new AuthResponse("tok", "u1", "alice"));

    when(plannerServiceClient.getProject("tok", PROJECT_ID))
        .thenThrow(
            new RemoteServiceException(401, "Unauthorized", null),
            new RemoteServiceException(403, "Forbidden", null),
            new RemoteServiceException(404, "Not found", null),
            new RemoteServiceException(502, "Down", null));

    ResponseEntity<byte[]> unauth = controller.downloadProjectPlanPdf(PROJECT_ID.toString());
    assertThat(unauth.getStatusCode()).isEqualTo(HttpStatus.FOUND);
    assertThat(unauth.getHeaders().getLocation()).hasToString("/login.xhtml");

    assertThat(controller.downloadProjectPlanPdf(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(controller.downloadProjectPlanPdf(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(controller.downloadProjectPlanPdf(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void returnsPdfWithAttachmentHeadersAndToleratesVisualError() {
    userSession.login(new AuthResponse("tok", "u1", "alice"));
    ProjectDetailDto project = sampleProject("Garden Shed 3x2!");
    ProjectVisualDto visual =
        new ProjectVisualDto(PROJECT_ID, "image/png", "abc", "", "16:9", "model", Instant.now());

    when(plannerServiceClient.getProject("tok", PROJECT_ID)).thenReturn(project);
    when(geminiServiceClient.getProjectVisual("tok", PROJECT_ID))
        .thenReturn(Optional.of(visual))
        .thenThrow(new RemoteServiceException(503, "Gemini down", null));
    when(pdfRenderer.render(project, visual)).thenReturn(PDF_BYTES);
    when(pdfRenderer.render(project, null)).thenReturn(PDF_BYTES);

    ResponseEntity<byte[]> withVisual = controller.downloadProjectPlanPdf(PROJECT_ID.toString());
    assertThat(withVisual.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(withVisual.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PDF);
    assertThat(withVisual.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
        .contains("attachment")
        .contains("shed-plan-garden-shed-3x2.pdf");
    assertThat(withVisual.getHeaders().getCacheControl()).contains("no-store");
    assertThat(withVisual.getBody()).isEqualTo(PDF_BYTES);

    ResponseEntity<byte[]> withoutVisual =
        controller.downloadProjectPlanPdf(" " + PROJECT_ID + " ");
    assertThat(withoutVisual.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(withoutVisual.getBody()).isEqualTo(PDF_BYTES);
  }

  @Test
  void sanitizesPdfFilenames() {
    assertThat(ProjectPlanPdfController.buildPdfFilename("Garden Shed"))
        .isEqualTo("shed-plan-garden-shed.pdf");
    assertThat(ProjectPlanPdfController.buildPdfFilename("  ***  "))
        .isEqualTo("shed-plan-project.pdf");
    assertThat(ProjectPlanPdfController.buildPdfFilename(null)).isEqualTo("shed-plan-project.pdf");
    String longName = "a".repeat(80);
    assertThat(ProjectPlanPdfController.buildPdfFilename(longName))
        .isEqualTo("shed-plan-" + "a".repeat(60) + ".pdf");
  }

  private ProjectDetailDto sampleProject(String name) {
    return new ProjectDetailDto(
        PROJECT_ID,
        "u1",
        name,
        "Desc",
        Instant.now(),
        null,
        null,
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        null,
        null,
        List.of(),
        List.of());
  }
}
