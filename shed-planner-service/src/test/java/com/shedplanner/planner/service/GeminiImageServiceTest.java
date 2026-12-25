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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class GeminiImageServiceTest {

  private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

  private MockRestServiceServer mockServer;
  private GeminiImageService service;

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
    service = new GeminiImageService(interactionsClient, properties, objectMapper);
  }

  @Test
  void sendsInteractionsRequestAndExtractsLastGeneratedImage() {
    String responseJson =
        """
        {
          "id": "int_123",
          "steps": [
            {
              "type": "thought",
              "content": []
            },
            {
              "type": "model_output",
              "content": [
                {"type": "text", "text": "Here is your shed render."},
                {"type": "image", "mime_type": "image/jpeg", "data": "firstImage=="},
                {"type": "image", "mime_type": "image/webp", "data": "finalImage=="}
              ]
            }
          ]
        }
        """;

    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "user-api-key"))
        .andExpect(header("Api-Revision", "2026-05-20"))
        .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
        .andExpect(jsonPath("$.model").value("gemini-nano-banana-2.1"))
        .andExpect(jsonPath("$.input").value("A timber garden shed"))
        .andExpect(jsonPath("$.response_format.type").value("image"))
        .andExpect(jsonPath("$.response_format.aspect_ratio").value("16:9"))
        .andExpect(jsonPath("$.response_format.image_size").value("1K"))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    GeneratedImage image = service.generateImage("user-api-key", "A timber garden shed", "16:9");

    assertThat(image.mimeType()).isEqualTo("image/webp");
    assertThat(image.imageBase64()).isEqualTo("finalImage==");
    assertThat(image.modelName()).isEqualTo("gemini-nano-banana-2.1");
    mockServer.verify();
  }

  @Test
  void sendsMultimodalRequestWithReferenceImageForConsistency() {
    String responseJson =
        """
        {
          "id": "int_ref",
          "steps": [
            {
              "type": "model_output",
              "content": [{"type": "image", "mime_type": "image/png", "data": "interiorImg=="}]
            }
          ]
        }
        """;

    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(header("x-goog-api-key", "user-api-key"))
        .andExpect(jsonPath("$.model").value("gemini-nano-banana-2.1"))
        .andExpect(jsonPath("$.input[0].type").value("text"))
        .andExpect(jsonPath("$.input[0].text").value("Show interior of the same shed"))
        .andExpect(jsonPath("$.input[1].type").value("image"))
        .andExpect(jsonPath("$.input[1].mime_type").value("image/png"))
        .andExpect(jsonPath("$.input[1].data").value("heroImg=="))
        .andExpect(jsonPath("$.response_format.aspect_ratio").value("16:9"))
        .andRespond(withSuccess(responseJson, MediaType.APPLICATION_JSON));

    GeneratedImage reference =
        new GeneratedImage("image/png", "heroImg==", "gemini-nano-banana-2.1");
    GeneratedImage image =
        service.generateImage("user-api-key", "Show interior of the same shed", "16:9", reference);

    assertThat(image.mimeType()).isEqualTo("image/png");
    assertThat(image.imageBase64()).isEqualTo("interiorImg==");
    mockServer.verify();
  }

  @Test
  void normalizesUnknownMimeTypeAndRejectsMissingImageOrBadJson() {
    String unknownMime =
        """
        {
          "steps": [
            {
              "type": "model_output",
              "content": [{"type": "image", "mime_type": "image/svg+xml", "data": "abc=="}]
            }
          ]
        }
        """;
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess(unknownMime, MediaType.APPLICATION_JSON));
    assertThat(service.generateImage("k", "p", "1:1").mimeType()).isEqualTo("image/png");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withSuccess(
                """
                {"steps":[{"type":"model_output","content":[{"type":"text","text":"No image"}]}]}
                """,
                MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("k", "p", "1:1"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess("not-json", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("k", "p", "1:1"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withSuccess("", MediaType.APPLICATION_JSON));
    assertThatThrownBy(() -> service.generateImage("k", "p", "1:1"))
        .isInstanceOf(GeminiIntegrationException.class);
  }

  @Test
  void mapsUnauthorizedForbiddenRateLimitAndServerErrors() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    assertThatThrownBy(() -> service.generateImage("bad", "p", "16:9"))
        .isInstanceOf(GeminiInvalidKeyException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.FORBIDDEN));
    assertThatThrownBy(() -> service.generateImage("bad", "p", "16:9"))
        .isInstanceOf(GeminiInvalidKeyException.class);

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiRateLimitException.class);

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withServerError());
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiIntegrationException.class);

    mockServer.reset();
    mockServer.expect(requestTo(BASE_URL + "/interactions")).andRespond(withResourceNotFound());
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiIntegrationException.class);
  }

  @Test
  void surfacesUpstreamErrorMessagesFromGoogle() {
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"error\":{\"message\":\"Billing account required\"}}"));
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiInvalidKeyException.class)
        .hasMessageContaining("Billing account required");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.BAD_REQUEST)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"message\":\"Unsupported aspect ratio\"}"));
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiIntegrationException.class)
        .hasMessageContaining("Unsupported aspect ratio");

    mockServer.reset();
    mockServer
        .expect(requestTo(BASE_URL + "/interactions"))
        .andRespond(
            withStatus(HttpStatus.TOO_MANY_REQUESTS)
                .contentType(MediaType.TEXT_PLAIN)
                .body("not-json"));
    assertThatThrownBy(() -> service.generateImage("k", "p", "16:9"))
        .isInstanceOf(GeminiRateLimitException.class)
        .hasMessageContaining("rate limit");
  }
}
