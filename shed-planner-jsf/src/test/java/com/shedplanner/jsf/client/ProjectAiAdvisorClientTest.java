package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shedplanner.jsf.dto.MaterialSubstitutionRequest;
import com.shedplanner.jsf.dto.PlanningExplainerRequest;
import com.shedplanner.jsf.dto.WeekendScheduleRequest;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProjectAiAdvisorClientTest {

  private static final String BASE_URL = "http://localhost:8082";
  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private MockRestServiceServer mockServer;
  private ProjectAiAdvisorClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
    client = new ProjectAiAdvisorClient(builder.build(), mapper);
  }

  @Test
  void handlesGetPostDeleteAndErrorMapping() {
    String auditUrl = BASE_URL + "/api/projects/" + PROJECT_ID + "/ai/design-audit";
    mockServer
        .expect(requestTo(auditUrl))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(withNoContent());
    assertThat(client.getDesignAudit("tok", PROJECT_ID)).isEmpty();

    mockServer.reset();
    mockServer
        .expect(requestTo(auditUrl))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                "{\"projectId\":\""
                    + PROJECT_ID
                    + "\",\"providerName\":\"LocalAI\",\"modelName\":\"qwen\",\"overallVerdict\":\"OK\",\"findings\":[]}",
                MediaType.APPLICATION_JSON));
    assertThat(client.runDesignAudit("tok", PROJECT_ID).providerName()).isEqualTo("LocalAI");

    mockServer.reset();
    mockServer
        .expect(requestTo(auditUrl))
        .andExpect(method(HttpMethod.POST))
        .andExpect(
            org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath(
                    "$.providerOverride")
                .value("LOCALAI"))
        .andRespond(
            withSuccess(
                "{\"projectId\":\""
                    + PROJECT_ID
                    + "\",\"providerName\":\"LocalAI\",\"modelName\":\"qwen\",\"overallVerdict\":\"OK\",\"findings\":[]}",
                MediaType.APPLICATION_JSON));
    assertThat(client.runDesignAudit("tok", PROJECT_ID, "LOCALAI").providerName())
        .isEqualTo("LocalAI");

    mockServer.reset();
    mockServer
        .expect(requestTo(auditUrl))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());
    client.deleteDesignAudit("tok", PROJECT_ID);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/projects/" + PROJECT_ID + "/ai/substitutions"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                "{\"projectId\":\"" + PROJECT_ID + "\",\"goal\":\"BALANCED\",\"options\":[]}",
                MediaType.APPLICATION_JSON));
    assertThat(
            client
                .runMaterialSubstitutions(
                    "tok", PROJECT_ID, new MaterialSubstitutionRequest("BALANCED"))
                .goal())
        .isEqualTo("BALANCED");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/projects/" + PROJECT_ID + "/ai/schedule"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withSuccess(
                "{\"projectId\":\"" + PROJECT_ID + "\",\"estimatedWeekends\":2,\"sessions\":[]}",
                MediaType.APPLICATION_JSON));
    assertThat(
            client
                .generateWeekendSchedule(
                    "tok",
                    PROJECT_ID,
                    new WeekendScheduleRequest("INTERMEDIATE", 1, 6, "HAND_TOOLS_ONLY"))
                .estimatedWeekends())
        .isEqualTo(2);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/projects/" + PROJECT_ID + "/ai/planning-explainer"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withServerError()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"LocalAI down\"}"));
    assertThatThrownBy(
            () ->
                client.generatePlanningExplainer(
                    "tok", PROJECT_ID, new PlanningExplainerRequest("Alex", "May")))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("LocalAI down");
  }
}
