package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withUnauthorizedRequest;

import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class PlannerServiceClientTest {

  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  @Test
  void listsCreatesAndGetsProjects() {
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
        .expect(requestTo("http://planner.local/api/projects"))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"id":"22222222-2222-2222-2222-222222222222","ownerId":"u1","name":"Shed","description":"Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","parameters":[],"materials":[],"stages":[],"cutList":[]}
                """,
                MediaType.APPLICATION_JSON));
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                """
                {"id":"22222222-2222-2222-2222-222222222222","ownerId":"u1","name":"Shed","description":"Desc","createdAt":"2026-01-01T00:00:00Z","frontViewSvg":"<svg/>","sideViewSvg":"<svg/>","parameters":[],"materials":[],"stages":[],"cutList":[]}
                """,
                MediaType.APPLICATION_JSON));

    List<ProjectSummaryDto> list = client.listProjects("tok");
    assertThat(list).hasSize(1);

    ProjectDetailDto created =
        client.createProject("tok", new CreateProjectRequest("Shed", "Desc", List.of()));
    assertThat(created.id()).isEqualTo(PROJECT_ID);

    ProjectDetailDto detail = client.getProject("tok", PROJECT_ID);
    assertThat(detail.name()).isEqualTo("Shed");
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
        .expect(requestTo("http://planner.local/api/projects"))
        .andRespond(
            req -> {
              throw new ResourceAccessException("down");
            });
    server
        .expect(requestTo("http://planner.local/api/projects/" + PROJECT_ID))
        .andRespond(withUnauthorizedRequest());

    assertThatThrownBy(() -> client.listProjects(null))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    assertThatThrownBy(
            () -> client.createProject("tok", new CreateProjectRequest("A", "B", List.of())))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
    assertThatThrownBy(() -> client.getProject("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(401));
    server.verify();
  }
}
