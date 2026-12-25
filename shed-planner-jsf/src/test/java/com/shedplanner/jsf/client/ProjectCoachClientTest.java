package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ProjectCoachClientTest {

  private static final String BASE_URL = "http://localhost:8082";
  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
  private static final String COACH_URL = BASE_URL + "/api/projects/" + PROJECT_ID + "/coach";

  private MockRestServiceServer mockServer;
  private ProjectCoachClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    client = new ProjectCoachClient(builder.build(), objectMapper);
  }

  @Test
  void getsConversationPresentNoContentAndErrors() {
    String json =
        """
        {
          "projectId": "22222222-2222-2222-2222-222222222222",
          "modelName": "gemini-helium",
          "lastInteractionId": "int_1",
          "updatedAt": "2026-01-15T10:00:00Z",
          "messages": [
            {"role": "USER", "content": "Q", "createdAt": "2026-01-15T10:00:00Z"}
          ]
        }
        """;
    mockServer
        .expect(requestTo(COACH_URL))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

    Optional<ProjectCoachConversationDto> present = client.getConversation("tok", PROJECT_ID);
    assertThat(present).isPresent();
    assertThat(present.get().lastInteractionId()).isEqualTo("int_1");
    assertThat(present.get().messages()).hasSize(1);

    mockServer.reset();
    mockServer.expect(requestTo(COACH_URL)).andRespond(withNoContent());
    assertThat(client.getConversation("tok", PROJECT_ID)).isEmpty();

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Bad project\"}"));
    assertThatThrownBy(() -> client.getConversation("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Bad project");

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("not-json"));
    assertThatThrownBy(() -> client.getConversation("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unable to load build coach conversation");

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(
            request -> {
              throw new IOException("down");
            });
    assertThatThrownBy(() -> client.getConversation("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
  }

  @Test
  void asksQuestionAndHandlesErrors() {
    String json =
        """
        {
          "projectId": "22222222-2222-2222-2222-222222222222",
          "modelName": "gemini-helium",
          "lastInteractionId": "int_2",
          "updatedAt": "2026-01-15T10:01:00Z",
          "messages": []
        }
        """;
    mockServer
        .expect(requestTo(COACH_URL))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(jsonPath("$.question").value("Best felt?"))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

    ProjectCoachConversationDto result =
        client.askQuestion("tok", PROJECT_ID, new CoachQuestionRequest("Best felt?"));
    assertThat(result.lastInteractionId()).isEqualTo("int_2");

    mockServer.reset();
    mockServer.expect(requestTo(COACH_URL)).andRespond(withServerError());
    assertThatThrownBy(
            () -> client.askQuestion("tok", PROJECT_ID, new CoachQuestionRequest("Best felt?")))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unable to ask the build coach");

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(
            request -> {
              throw new IOException("down");
            });
    assertThatThrownBy(
            () -> client.askQuestion("tok", PROJECT_ID, new CoachQuestionRequest("Best felt?")))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
  }

  @Test
  void clearsConversationAndHandlesErrors() {
    mockServer
        .expect(requestTo(COACH_URL))
        .andExpect(method(HttpMethod.DELETE))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(withNoContent());
    client.clearConversation("tok", PROJECT_ID);
    mockServer.verify();

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(
            withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Project missing\"}"));
    assertThatThrownBy(() -> client.clearConversation("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Project missing");

    mockServer.reset();
    mockServer
        .expect(requestTo(COACH_URL))
        .andRespond(
            request -> {
              throw new IOException("down");
            });
    assertThatThrownBy(() -> client.clearConversation("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .satisfies(ex -> assertThat(((RemoteServiceException) ex).getStatusCode()).isEqualTo(503));
  }
}
