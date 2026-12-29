package com.shedplanner.jsf.client;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.GenerateVisualViewRequest;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import java.io.IOException;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiServiceClientTest {

  private static final String BASE_URL = "http://localhost:8082";
  private static final UUID PROJECT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

  private MockRestServiceServer mockServer;
  private GeminiServiceClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    client = new GeminiServiceClient(builder.build(), new ObjectMapper());
  }

  @Test
  void managesGeminiKeySettings() {
    mockServer
        .expect(requestTo(BASE_URL + "/api/gemini-settings"))
        .andExpect(method(HttpMethod.GET))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(
            withSuccess(
                "{\"configured\":true,\"maskedKey\":\"AIza...1234\",\"updatedAt\":\"2026-01-15T10:00:00Z\",\"localAiFallbackEnabled\":true,\"localAiModel\":\"flux.1-dev-ggml\"}",
                MediaType.APPLICATION_JSON));
    GeminiKeyStatusDto status = client.getKeyStatus("tok");
    assertThat(status.configured()).isTrue();
    assertThat(status.maskedKey()).isEqualTo("AIza...1234");
    assertThat(status.localAiFallbackEnabled()).isTrue();
    assertThat(status.localAiModel()).isEqualTo("flux.1-dev-ggml");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/gemini-settings"))
        .andExpect(method(HttpMethod.PUT))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(jsonPath("$.apiKey").value("AIzaSyKey123456"))
        .andRespond(
            withSuccess(
                "{\"configured\":true,\"maskedKey\":\"AIza...3456\",\"updatedAt\":\"2026-01-15T10:00:00Z\",\"localAiFallbackEnabled\":true,\"localAiModel\":\"flux.1-dev-ggml\"}",
                MediaType.APPLICATION_JSON));
    assertThat(client.saveApiKey("tok", "AIzaSyKey123456").maskedKey()).isEqualTo("AIza...3456");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/gemini-settings"))
        .andExpect(method(HttpMethod.DELETE))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andRespond(withNoContent());
    client.deleteApiKey("tok");
    mockServer.verify();
  }

  @Test
  void managesProjectVisualsAndHandlesNoContent() {
    String visualUrl = BASE_URL + "/api/projects/" + PROJECT_ID + "/visual";
    mockServer
        .expect(requestTo(visualUrl))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withNoContent());
    assertThat(client.getProjectVisual("tok", PROJECT_ID)).isEmpty();

    String json =
        """
        {
          "projectId": "22222222-2222-2222-2222-222222222222",
          "mimeType": "image/png",
          "imageBase64": "abc==",
          "settingNote": "Garden",
          "aspectRatio": "16:9",
          "modelName": "gemini-nano-banana-2.1",
          "generatedAt": "2026-01-15T10:00:00Z"
        }
        """;
    mockServer.reset();
    mockServer
        .expect(requestTo(visualUrl))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    assertThat(client.getProjectVisual("tok", PROJECT_ID))
        .map(ProjectVisualDto::imageBase64)
        .contains("abc==");

    mockServer.reset();
    mockServer
        .expect(requestTo(visualUrl))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.settingNote").value("Garden"))
        .andExpect(jsonPath("$.aspectRatio").value("16:9"))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    assertThat(
            client
                .generateProjectVisual(
                    "tok", PROJECT_ID, new GenerateVisualRequest("Garden", "16:9"))
                .modelName())
        .isEqualTo("gemini-nano-banana-2.1");

    mockServer.reset();
    mockServer
        .expect(requestTo(visualUrl + "/views/exterior_front_angle"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
        .andExpect(jsonPath("$.settingNote").value("Garden"))
        .andExpect(jsonPath("$.aspectRatio").value("16:9"))
        .andExpect(jsonPath("$.seed").value(572662306))
        .andExpect(jsonPath("$.resetExisting").value(true))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    assertThat(
            client
                .generateProjectVisualView(
                    "tok",
                    PROJECT_ID,
                    "exterior_front_angle",
                    new GenerateVisualViewRequest("Garden", "16:9", 572662306, true))
                .imageBase64())
        .isEqualTo("abc==");

    mockServer.reset();
    mockServer
        .expect(requestTo(visualUrl))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());
    client.deleteProjectVisual("tok", PROJECT_ID);
    mockServer.verify();
  }

  @Test
  void extractsRemoteErrorMessageAndHandlesNetworkFailures() {
    String visualUrl = BASE_URL + "/api/projects/" + PROJECT_ID + "/visual";
    mockServer
        .expect(requestTo(visualUrl))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":\"GEMINI_KEY_NOT_CONFIGURED\",\"message\":\"Add your key\"}"));
    assertThatThrownBy(
            () ->
                client.generateProjectVisual(
                    "tok", PROJECT_ID, new GenerateVisualRequest("", "16:9")))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Add your key")
        .extracting("statusCode")
        .isEqualTo(400);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/gemini-settings"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            withBadRequest().contentType(MediaType.TEXT_PLAIN).body("non-json error response"));
    assertThatThrownBy(() -> client.getKeyStatus("tok"))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unable to load Gemini API key status");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/api/gemini-settings"))
        .andExpect(method(HttpMethod.GET))
        .andRespond(
            request -> {
              throw new IOException("connection reset");
            });
    assertThatThrownBy(() -> client.getKeyStatus("tok"))
        .isInstanceOf(RemoteServiceException.class)
        .extracting("statusCode")
        .isEqualTo(503);
  }

  @Test
  void managesProjectPriceChecksAndHandlesErrors() {
    String priceCheckUrl = BASE_URL + "/api/projects/" + PROJECT_ID + "/price-check";
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withNoContent());
    assertThat(client.getProjectPriceCheck("tok", PROJECT_ID)).isEmpty();

    String json =
        """
        {
          "projectId": "22222222-2222-2222-2222-222222222222",
          "region": "UK",
          "modelName": "gemini-helium",
          "summary": "Matches market",
          "staticTotalGbp": 100.00,
          "liveTotalGbp": 110.00,
          "differenceGbp": 10.00,
          "checkedAt": "2026-01-15T10:00:00Z",
          "items": [],
          "sources": [],
          "searchQueries": ["timber price uk"]
        }
        """;
    mockServer.reset();
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.GET))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    assertThat(client.getProjectPriceCheck("tok", PROJECT_ID))
        .map(ProjectPriceCheckDto::modelName)
        .contains("gemini-helium");

    mockServer.reset();
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.POST))
        .andExpect(jsonPath("$.region").value("Yorkshire"))
        .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    assertThat(
            client
                .runProjectPriceCheck("tok", PROJECT_ID, new CheckPricesRequest("Yorkshire"))
                .liveTotalGbp())
        .isEqualByComparingTo("110.00");

    mockServer.reset();
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withNoContent());
    client.deleteProjectPriceCheck("tok", PROJECT_ID);

    mockServer.reset();
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"No materials\"}"));
    assertThatThrownBy(
            () -> client.runProjectPriceCheck("tok", PROJECT_ID, new CheckPricesRequest("UK")))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("No materials");

    mockServer.reset();
    mockServer
        .expect(requestTo(priceCheckUrl))
        .andExpect(method(HttpMethod.DELETE))
        .andRespond(withBadRequest().contentType(MediaType.TEXT_PLAIN).body("error"));
    assertThatThrownBy(() -> client.deleteProjectPriceCheck("tok", PROJECT_ID))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unable to clear live price check");

    mockServer.reset();
    mockServer
        .expect(
            requestTo(
                BASE_URL + "/api/projects/" + PROJECT_ID + "/visual/views/exterior_front_angle"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            withBadRequest()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Unknown visual view\"}"));
    assertThatThrownBy(
            () ->
                client.generateProjectVisualView(
                    "tok",
                    PROJECT_ID,
                    "exterior_front_angle",
                    new GenerateVisualViewRequest("Garden", "16:9", 42, true)))
        .isInstanceOf(RemoteServiceException.class)
        .hasMessage("Unknown visual view");

    mockServer.reset();
    mockServer
        .expect(
            requestTo(
                BASE_URL + "/api/projects/" + PROJECT_ID + "/visual/views/exterior_front_angle"))
        .andExpect(method(HttpMethod.POST))
        .andRespond(
            request -> {
              throw new IOException("connection refused");
            });
    assertThatThrownBy(
            () ->
                client.generateProjectVisualView(
                    "tok",
                    PROJECT_ID,
                    "exterior_front_angle",
                    new GenerateVisualViewRequest("Garden", "16:9", 42, true)))
        .isInstanceOf(RemoteServiceException.class)
        .extracting("statusCode")
        .isEqualTo(503);
    mockServer.verify();
  }
}
