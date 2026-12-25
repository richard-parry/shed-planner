package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiCoachServiceTest {

  private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

  private MockRestServiceServer mockServer;
  private GeminiCoachService service;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    GeminiProperties properties =
        new GeminiProperties(
            BASE_URL,
            "gemini-nano-banana-2.1",
            "gemini-helium",
            "2026-05-20",
            "encryption-secret",
            5,
            10);
    ObjectMapper objectMapper = new ObjectMapper();
    GeminiInteractionsClient interactionsClient =
        new GeminiInteractionsClient(builder.build(), properties, objectMapper);
    service = new GeminiCoachService(interactionsClient, properties, objectMapper);
  }

  @Test
  void firstTurnOmitsPreviousInteractionIdAndSendsStoreTrue() {
    String responseJson =
        """
        {
          "id": "int_turn_1",
          "steps": [
            {
              "type": "model_output",
              "content": [{"type": "text", "text": "Use treated C24 bearers."}]
            }
          ]
        }
        """;
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "user-key"))
        .andExpect(header("Api-Revision", "2026-05-20"))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.model").value("gemini-helium"))
        .andExpect(jsonPath("$.system_instruction").value("Coach instruction"))
        .andExpect(jsonPath("$.input").value("Which bearers should I use?"))
        .andExpect(jsonPath("$.store").value(true))
        .andExpect(jsonPath("$.previous_interaction_id").doesNotExist())
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    CoachReply reply =
        service.askCoach(
            new CoachTurnRequest(
                "user-key", "Coach instruction", "Which bearers should I use?", "  "));

    assertThat(reply.interactionId()).isEqualTo("int_turn_1");
    assertThat(reply.answerText()).isEqualTo("Use treated C24 bearers.");
    assertThat(reply.modelName()).isEqualTo("gemini-helium");
    mockServer.verify();
  }

  @Test
  void followUpTurnChainsPreviousInteractionId() {
    String responseJson =
        """
        {
          "id": "int_turn_2",
          "steps": [
            {
              "type": "model_output",
              "content": [{"type": "text", "text": "Space bearers at 400mm centres."}]
            }
          ]
        }
        """;
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(jsonPath("$.previous_interaction_id").value("int_turn_1"))
        .andExpect(jsonPath("$.store").value(true))
        .andExpect(jsonPath("$.system_instruction").value("Coach instruction"))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    CoachReply reply =
        service.askCoach(
            new CoachTurnRequest("user-key", "Coach instruction", "What spacing?", " int_turn_1 "));

    assertThat(reply.interactionId()).isEqualTo("int_turn_2");
    assertThat(reply.answerText()).isEqualTo("Space bearers at 400mm centres.");
    mockServer.verify();
  }

  @Test
  void mapsExpiredPreviousInteractionErrorsAndStandardErrors() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.NOT_FOUND)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Interaction not found\"}}"));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", "int_old")))
        .isInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessageContaining("Interaction not found");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Unknown interaction\"}"));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", "int_old")))
        .isInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessageContaining("Unknown interaction");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", null)))
        .isInstanceOf(GeminiIntegrationException.class)
        .isNotInstanceOf(GeminiInteractionExpiredException.class);

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withResourceNotFound());
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", null)))
        .isInstanceOf(GeminiIntegrationException.class)
        .isNotInstanceOf(GeminiInteractionExpiredException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("bad", "sys", "q", null)))
        .isInstanceOf(GeminiInvalidKeyException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.FORBIDDEN));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("bad", "sys", "q", null)))
        .isInstanceOf(GeminiInvalidKeyException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", null)))
        .isInstanceOf(GeminiRateLimitException.class);

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withServerError());
    assertThatThrownBy(() -> service.askCoach(new CoachTurnRequest("k", "sys", "q", null)))
        .isInstanceOf(GeminiIntegrationException.class);
  }
}
