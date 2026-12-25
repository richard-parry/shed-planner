package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class PlannerServiceClientTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Test
  void listsCreatesPreviewsAndGetsProjects() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://planner.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    PlannerServiceClient client = new PlannerServiceClient(builder.build());

    server
        .expect(requestTo("http://planner.local/api/projects"))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                [{"id":"22222222-2222-2222-2222-222222222222","name":"Shed","description":"Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>"}]
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects/preview"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","floorFramingSvg":"<svg/>","widthMeters":2.4,"lengthMeters":3.0,"footprintAreaM2":7.2,"eavesHeightMeters":2.2,"ridgeHeightMeters":2.69,"roofPitchDegrees":22.0,"roofPitchSummary":"Apex Roof","estimatedTotalCost":999.00,"costBreakdown":[{"category":"Foundation & Base","estimatedCost":200.00}],"planningStatus":{"enabled":false,"level":"DISABLED","status":"NOT_CHECKED","headline":"Not checked"}}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects"))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"id":"22222222-2222-2222-2222-222222222222","ownerId":"u1","name":"Shed","description":"Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","parameters":[],"materials":[],"stages":[],"cutList":[],"ukPlanningAssessment":{"enabled":false,"status":"NOT_CHECKED","headline":"Not Checked","summary":"","overallHeightMeters":2.5,"eavesHeightMeters":2.2,"floorAreaM2":6.0,"checks":[],"advisoryNotes":[]},"diyChecklist":{"toolsAndPpe":[],"baseGotchas":[],"roofGotchas":[],"costTips":[]}}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"id":"22222222-2222-2222-2222-222222222222","ownerId":"u1","name":"Shed","description":"Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","parameters":[],"materials":[],"stages":[],"cutList":[],"ukPlanningAssessment":{"enabled":false,"status":"NOT_CHECKED","headline":"Not Checked","summary":"","overallHeightMeters":2.5,"eavesHeightMeters":2.2,"floorAreaM2":6.0,"checks":[],"advisoryNotes":[]},"diyChecklist":{"toolsAndPpe":[],"baseGotchas":[],"roofGotchas":[],"costTips":[]}}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andExpect(method(HttpMethod.PUT))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"id":"22222222-2222-2222-2222-222222222222","ownerId":"u1","name":"Updated Shed","description":"Updated Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","parameters":[],"materials":[],"stages":[],"cutList":[],"ukPlanningAssessment":{"enabled":false,"status":"NOT_CHECKED","headline":"Not Checked","summary":"","overallHeightMeters":2.5,"eavesHeightMeters":2.2,"floorAreaM2":6.0,"checks":[],"advisoryNotes":[]},"diyChecklist":{"toolsAndPpe":[],"baseGotchas":[],"roofGotchas":[],"costTips":[]}}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID + "/checklist"))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"toolsAndPpe":[{"itemKey":"ppe_eyes_ears","category":"PPE","title":"Glasses","detail":"Wear","essential":true,"completed":true}],"baseGotchas":[],"roofGotchas":[],"costTips":[]}
                """,
                MediaType.APPLICATION_JSON));

    List<ProjectSummaryDto> list = client.listProjects("tok");
    assertThat(list).hasSize(1);

    ProjectPreviewDto preview = client.previewProject("tok", new ProjectPreviewRequest(List.of()));
    assertThat(preview.footprintAreaM2()).isEqualTo(7.2);
    assertThat(preview.estimatedTotalCost()).isEqualByComparingTo("999.00");
    assertThat(preview.costBreakdown()).hasSize(1);
    assertThat(preview.planningStatus().level()).isEqualTo("DISABLED");

    ProjectDetailDto created =
        client.createProject("tok", new CreateProjectRequest("Shed", "Desc", List.of()));
    assertThat(created.id()).isEqualTo(PROJECT_ID);
    assertThat(created.ukPlanningAssessment().status()).isEqualTo("NOT_CHECKED");
    assertThat(created.diyChecklist()).isNotNull();

    ProjectDetailDto detail = client.getProject("tok", PROJECT_ID);
    assertThat(detail.name()).isEqualTo("Shed");
    assertThat(detail.ukPlanningAssessment().enabled()).isFalse();
    assertThat(detail.diyChecklist()).isNotNull();

    ProjectDetailDto updatedProject =
        client.updateProject(
            "tok", PROJECT_ID, new CreateProjectRequest("Updated Shed", "Updated Desc", List.of()));
    assertThat(updatedProject.id()).isEqualTo(PROJECT_ID);
    assertThat(updatedProject.name()).isEqualTo("Updated Shed");

    DiyChecklistDto updated =
        client.updateChecklistItem(
            "tok", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", true));
    assertThat(updated.toolsAndPpe()).hasSize(1);
    assertThat(updated.toolsAndPpe().get(0).itemKey()).isEqualTo("ppe_eyes_ears");
    assertThat(updated.toolsAndPpe().get(0).completed()).isTrue();
    server.verify();
  }

  @Test
  void wrapsHttpAndTransportErrors() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://planner.local");
    MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    PlannerServiceClient client = new PlannerServiceClient(builder.build());

    server
        .expect(requestTo("http://planner.local/api/projects"))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://planner.local/api/projects/preview"))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://planner.local/api/projects/preview"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    server
        .expect(requestTo("http://planner.local/api/projects"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID + "/checklist"))
        .andRespond(withUnauthorizedRequest());
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID + "/checklist"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });

    assertThatThrownBy(() -> client.listProjects(null))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(() -> client.previewProject("tok", new ProjectPreviewRequest(List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(() -> client.previewProject("tok", new ProjectPreviewRequest(List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    assertThatThrownBy(
            () -> client.createProject("tok", new CreateProjectRequest("A", "B", List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    assertThatThrownBy(() -> client.getProject("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(
            () ->
                client.updateProject(
                    "tok", PROJECT_ID, new CreateProjectRequest("U", "D", List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(
            () ->
                client.updateProject(
                    "tok", PROJECT_ID, new CreateProjectRequest("U", "D", List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    assertThatThrownBy(
            () ->
                client.updateChecklistItem(
                    "tok", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", true)))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(
            () ->
                client.updateChecklistItem(
                    "tok", PROJECT_ID, new UpdateChecklistItemRequest("ppe_eyes_ears", true)))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    server.verify();
  }
}
