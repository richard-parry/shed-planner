package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.LocalAiProperties;
import com.shedplanner.planner.service.AiTextProvider.AiChatMessage;
import com.shedplanner.planner.service.AiTextProvider.AiTextRequest;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class LocalAiTextServiceTest {

  private static final String BASE_URL = "http://localhost:8085";

  private MockRestServiceServer mockServer;
  private LocalAiTextService service;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    LocalAiProperties props =
        new LocalAiProperties(
            true, BASE_URL, "flux.1-dev-ggml", "gemma-3-4b-it", "local-key", 5, 10);
    service = new LocalAiTextService(builder.build(), props, new ObjectMapper());
  }

  @Test
  void sendsChatCompletionsRequestAndExtractsContent() {
    mockServer
        .expect(requestTo(BASE_URL + "/v1/chat/completions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer local-key"))
        .andExpect(jsonPath("$.model").value("gemma-3-4b-it"))
        .andExpect(jsonPath("$.response_format.type").value("json_object"))
        .andExpect(jsonPath("$.messages.length()").value(3))
        .andRespond(
            withSuccess(
                "{\"choices\":[{\"message\":{\"content\":\"{\\\"ok\\\":true}\"}}]}",
                MediaType.APPLICATION_JSON));

    AiTextResponse response =
        service.generateText(
            new AiTextRequest(
                null,
                "Be helpful",
                List.of(new AiChatMessage("user", "Prior")),
                "Audit this",
                Map.of("type", "object"),
                "Audit"));
    assertThat(response.providerName()).isEqualTo("LocalAI");
    assertThat(response.modelName()).isEqualTo("gemma-3-4b-it");
    assertThat(response.text()).isEqualTo("{\"ok\":true}");
    mockServer.verify();
  }

  @Test
  void mapsErrorsAndEmptyChoicesToLocalAiIntegrationException() {
    mockServer
        .expect(requestTo(BASE_URL + "/v1/chat/completions"))
        .andRespond(withSuccess("{\"choices\":[]}", MediaType.APPLICATION_JSON));
    assertThatThrownBy(
            () ->
                service.generateText(
                    new AiTextRequest(null, "sys", List.of(), "hi", null, "Coach")))
        .isInstanceOf(LocalAiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/chat/completions"))
        .andRespond(
            withServerError()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Backend overloaded\"}}"));
    assertThatThrownBy(
            () ->
                service.generateText(
                    new AiTextRequest(null, "sys", List.of(), "hi", null, "Coach")))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("Backend overloaded");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/chat/completions"))
        .andRespond(
            req -> {
              throw new IOException("refused");
            });
    assertThatThrownBy(
            () ->
                service.generateText(
                    new AiTextRequest(null, "sys", List.of(), "hi", null, "Coach")))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("Unable to communicate with LocalAI");
  }
}
