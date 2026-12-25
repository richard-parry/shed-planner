package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.shedplanner.jsf.client.PlannerServiceClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AuthResponse;
import com.shedplanner.jsf.dto.CutListItemDto;
import com.shedplanner.jsf.dto.MaterialItemDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class ProjectPlanCsvControllerTest {

  private static final UUID PROJECT_ID = UUID.randomUUID();

  private PlannerServiceClient plannerServiceClient;
  private UserSessionBean userSession;
  private ProjectPlanCsvController controller;

  @BeforeEach
  void setUp() {
    plannerServiceClient = mock(PlannerServiceClient.class);
    userSession = new UserSessionBean("admin");
    controller = new ProjectPlanCsvController(plannerServiceClient, userSession);
  }

  @Test
  void redirectsUnauthenticatedAndRejectsInvalidIds() {
    assertThat(controller.downloadMaterialsCsv(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.FOUND);
    assertThat(controller.downloadCutListCsv(PROJECT_ID.toString()).getHeaders().getLocation())
        .hasToString("/login.xhtml");

    userSession.login(new AuthResponse("tok", "u1", "alice"));
    assertThat(controller.downloadMaterialsCsv("bad-id").getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(controller.downloadCutListCsv("  ").getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(controller.downloadCutListCsv(null).getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void mapsRemoteServiceErrors() {
    userSession.login(new AuthResponse("tok", "u1", "alice"));
    when(plannerServiceClient.getProject("tok", PROJECT_ID))
        .thenThrow(
            new RemoteServiceException(401, "Unauth", null),
            new RemoteServiceException(403, "Forbidden", null),
            new RemoteServiceException(404, "Missing", null),
            new RemoteServiceException(502, "Down", null));

    assertThat(controller.downloadMaterialsCsv(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.FOUND);
    assertThat(controller.downloadMaterialsCsv(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.FORBIDDEN);
    assertThat(controller.downloadCutListCsv(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(controller.downloadCutListCsv(PROJECT_ID.toString()).getStatusCode())
        .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
  }

  @Test
  void streamsMaterialsAndCutListCsvWithSafeHeadersAndFilenames() {
    userSession.login(new AuthResponse("tok", "u1", "alice"));
    ProjectDetailDto project =
        new ProjectDetailDto(
            PROJECT_ID,
            "u1",
            "My Garden Shed!",
            "Desc",
            Instant.now(),
            "<svg/>",
            "<svg/>",
            List.of(),
            List.of(
                new MaterialItemDto(
                    "Blocks",
                    BigDecimal.TEN,
                    "blocks",
                    new BigDecimal("65.00"),
                    "TP",
                    "Base & Floor")),
            List.of(),
            List.of(
                new CutListItemDto(
                    "Stage 2: Floor",
                    "Rim Joist",
                    "47x100mm",
                    2,
                    "3000mm",
                    "3.0m stock",
                    "Cut square")),
            null,
            null,
            List.of(),
            List.of());
    when(plannerServiceClient.getProject("tok", PROJECT_ID)).thenReturn(project);

    ResponseEntity<byte[]> matResp = controller.downloadMaterialsCsv(PROJECT_ID.toString());
    assertThat(matResp.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(matResp.getHeaders().getFirst(HttpHeaders.CONTENT_TYPE)).startsWith("text/csv");
    assertThat(matResp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
        .contains("attachment")
        .contains("shed-materials-my-garden-shed.csv");
    assertThat(matResp.getHeaders().getFirst("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(matResp.getHeaders().getCacheControl()).contains("no-store");
    assertThat(new String(matResp.getBody(), StandardCharsets.UTF_8)).contains("Blocks");

    ResponseEntity<byte[]> cutResp = controller.downloadCutListCsv(" " + PROJECT_ID + " ");
    assertThat(cutResp.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(cutResp.getHeaders().getFirst(HttpHeaders.CONTENT_DISPOSITION))
        .contains("shed-cut-list-my-garden-shed.csv");
    assertThat(new String(cutResp.getBody(), StandardCharsets.UTF_8)).contains("Rim Joist");

    assertThat(ProjectPlanCsvController.buildCsvFilename("shed-materials-", null))
        .isEqualTo("shed-materials-project.csv");
    assertThat(ProjectPlanCsvController.buildCsvFilename("shed-materials-", "  ***  "))
        .isEqualTo("shed-materials-project.csv");
    assertThat(ProjectPlanCsvController.buildCsvFilename("shed-materials-", "a".repeat(80)))
        .isEqualTo("shed-materials-" + "a".repeat(60) + ".csv");
  }
}
