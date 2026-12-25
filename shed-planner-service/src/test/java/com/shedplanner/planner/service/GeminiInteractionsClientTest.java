package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiInteractionsClientTest {

  private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

  private MockRestServiceServer mockServer;
  private GeminiInteractionsClient client;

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
    client = new GeminiInteractionsClient(builder.build(), properties, new ObjectMapper());
  }

  @Test
  void postsInteractionWithHeadersAndReturnsBody() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "user-api-key"))
        .andExpect(header("Api-Revision", "2026-05-20"))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.model").value("gemini-helium"))
        .andRespond(withSuccess("{\"id\":\"int_1\"}", MediaType.APPLICATION_JSON));

    String response =
        client.postInteraction("user-api-key", Map.of("model", "gemini-helium"), "Test op");

    assertThat(response).isEqualTo("{\"id\":\"int_1\"}");
    mockServer.verify();
  }

  @Test
  void mapsUnauthorizedAndForbiddenWithUpstreamMessageExtractionAndSanitization() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Bad\\nkey\\rvalue\"}}"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Test op"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessage(
            "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
                + " settings: Bad key value");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Access denied\"}"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Test op"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessage(
            "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
                + " settings: Access denied");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.UNAUTHORIZED).contentType(MediaType.TEXT_PLAIN).body("not-json"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Test op"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessage(
            "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
                + " settings.");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.FORBIDDEN));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Test op"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessage(
            "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
                + " settings.");
  }

  @Test
  void mapsRateLimitExpiredInteractionAndGenericHttpErrors() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Quota exceeded\"}}"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Test op"))
        .isInstanceOf(GeminiRateLimitException.class)
        .hasMessage(
            "Gemini API rate limit or quota exceeded. Please wait and try again: Quota exceeded");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Expired\"}"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini coach", true))
        .isInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessage(
            "Previous Gemini build coach interaction expired or could not be found: Expired");

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withResourceNotFound());
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini coach", true))
        .isInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessage("Previous Gemini build coach interaction expired or could not be found.");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.BAD_REQUEST));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini coach", false))
        .isInstanceOf(GeminiIntegrationException.class)
        .isNotInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessage("Gemini coach failed (HTTP 400)");

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withResourceNotFound());
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini coach", false))
        .isInstanceOf(GeminiIntegrationException.class)
        .isNotInstanceOf(GeminiInteractionExpiredException.class)
        .hasMessage("Gemini coach failed (HTTP 404)");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withServerError()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Backend down\"}}"));
    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini image generation"))
        .isInstanceOf(GeminiIntegrationException.class)
        .hasMessage("Gemini image generation failed (HTTP 500): Backend down");
  }

  @Test
  void wrapsTransportFailureInGeminiIntegrationException() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withException(new IOException("Connection reset")));

    assertThatThrownBy(() -> client.postInteraction("k", Map.of(), "Gemini image generation"))
        .isInstanceOf(GeminiIntegrationException.class)
        .hasMessage("Unable to communicate with the Gemini API. Please try again later.")
        .hasRootCauseInstanceOf(IOException.class);
  }
}
