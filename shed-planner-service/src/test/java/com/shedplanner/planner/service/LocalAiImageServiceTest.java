package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.headerDoesNotExist;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.LocalAiProperties;
import java.io.IOException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class LocalAiImageServiceTest {

  private static final String BASE_URL = "http://localhost:8085";

  private RestClient.Builder builder;
  private MockRestServiceServer mockServer;
  private LocalAiImageService service;

  @BeforeEach
  void setUp() {
    builder = RestClient.builder().baseUrl(BASE_URL);
    mockServer = MockRestServiceServer.bindTo(builder).build();
    LocalAiProperties properties =
        new LocalAiProperties(true, BASE_URL, "flux.1-dev-ggml", "gemma-3-4b-it", "", 5, 10);
    service = new LocalAiImageService(builder.build(), properties, new ObjectMapper());
  }

  @Test
  void mapsAspectRatiosOmitsBlankAuthHeaderAndExtractsPlainBase64() {
    String responseJson =
        """
        {
          "created": 1711000000,
          "data": [{"b64_json": "iVBORw0KGgo="}]
        }
        """;

    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(headerDoesNotExist(HttpHeaders.AUTHORIZATION))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.model").value("flux.1-dev-ggml"))
        .andExpect(jsonPath("$.prompt").value("A timber garden shed"))
        .andExpect(jsonPath("$.n").value(1))
        .andExpect(jsonPath("$.size").value("1024x576"))
        .andExpect(jsonPath("$.response_format").value("b64_json"))
        .andExpect(jsonPath("$.seed").doesNotExist())
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    GeneratedImage generated = service.generateImage("A timber garden shed", "16:9");
    assertThat(generated.mimeType()).isEqualTo("image/png");
    assertThat(generated.imageBase64()).isEqualTo("iVBORw0KGgo=");
    assertThat(generated.modelName()).isEqualTo("flux.1-dev-ggml");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andExpect(jsonPath("$.seed").value(572662306))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));
    assertThat(service.generateImage("A timber garden shed", "16:9", 572662306).imageBase64())
        .isEqualTo("iVBORw0KGgo=");

    assertAspectRatioMapsTo("4:3", "1024x768", responseJson);
    assertAspectRatioMapsTo("3:2", "960x640", responseJson);
    assertAspectRatioMapsTo("1:1", "1024x1024", responseJson);
    assertAspectRatioMapsTo("unknown", "1024x576", responseJson);
    assertAspectRatioMapsTo(null, "1024x576", responseJson);
    assertAspectRatioMapsTo("   ", "1024x576", responseJson);
    mockServer.verify();
  }

  @Test
  void sendsBearerHeaderWhenApiKeyIsConfiguredAndParsesDataUri() {
    RestClient.Builder authBuilder = RestClient.builder().baseUrl(BASE_URL);
    MockRestServiceServer authServer = MockRestServiceServer.bindTo(authBuilder).build();
    LocalAiProperties properties =
        new LocalAiProperties(
            true, BASE_URL, "flux.1-dev-ggml", "gemma-3-4b-it", "  not-needed  ", 5, 10);
    LocalAiImageService authService =
        new LocalAiImageService(authBuilder.build(), properties, new ObjectMapper());

    authServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer not-needed"))
        .andRespond(
            withSuccess(
                "{\"data\":[{\"b64_json\":\"data:image/jpeg;base64,/9j/4AAQ==\"}]}",
                MediaType.APPLICATION_JSON));

    GeneratedImage jpeg = authService.generateImage("Shed", "4:3");
    assertThat(jpeg.mimeType()).isEqualTo("image/jpeg");
    assertThat(jpeg.imageBase64()).isEqualTo("/9j/4AAQ==");

    authServer.reset();
    authServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(
            withSuccess(
                "{\"data\":[{\"b64_json\":\"data:image/svg+xml;base64,PHN2Zz4=\"}]}",
                MediaType.APPLICATION_JSON));
    GeneratedImage normalized = authService.generateImage("Shed", "4:3");
    assertThat(normalized.mimeType()).isEqualTo("image/png");
    assertThat(normalized.imageBase64()).isEqualTo("PHN2Zz4=");
    authServer.verify();
  }

  @Test
  void rejectsMissingOrInvalidImageResponses() {
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(withSuccess("", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("p", "1:1"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("empty response");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("p", "1:1"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("Unable to parse");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(withSuccess("{\"data\":[]}", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("p", "1:1"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("no image content");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(withSuccess("{\"data\":[{\"b64_json\":\"   \"}]}", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("p", "1:1"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("no base64 image content");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(
            withSuccess(
                "{\"data\":[{\"b64_json\":\"data:image/png;base64,   \"}]}",
                MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("p", "1:1"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("no base64 image content");
  }

  @Test
  void mapsHttpAndNetworkErrorsToLocalAiIntegrationException() {
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Model not found\"}}"));
    assertThatThrownBy(() -> service.generateImage("p", "16:9"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("HTTP 400")
        .hasMessageContaining("Model not found");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(
            withServerError()
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Out of memory\"}"));
    assertThatThrownBy(() -> service.generateImage("p", "16:9"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("HTTP 500")
        .hasMessageContaining("Out of memory");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(withResourceNotFound().contentType(MediaType.TEXT_PLAIN).body("not-json"));
    assertThatThrownBy(() -> service.generateImage("p", "16:9"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("HTTP 404");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andRespond(
            request -> {
              throw new IOException("connection refused");
            });
    assertThatThrownBy(() -> service.generateImage("p", "16:9"))
        .isInstanceOf(LocalAiIntegrationException.class)
        .hasMessageContaining("Unable to communicate with LocalAI")
        .hasMessageContaining(BASE_URL);
  }

  private void assertAspectRatioMapsTo(String aspectRatio, String expectedSize, String body) {
    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/v1/images/generations"))
        .andExpect(jsonPath("$.size").value(expectedSize))
        .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    assertThat(service.generateImage("Prompt", aspectRatio).imageBase64())
        .isEqualTo("iVBORw0KGgo=");
  }
}
