package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GeminiPriceCheckService {

  private static final Logger LOGGER = LoggerFactory.getLogger(GeminiPriceCheckService.class);
  private static final String API_KEY_HEADER = "x-goog-api-key";
  private static final String API_REVISION_HEADER = "Api-Revision";
  private static final String GOOGLE_SEARCH_TOOL = "google_search";
  private static final String TEXT_FORMAT_TYPE = "text";
  private static final int STATUS_UNAUTHORIZED = 401;
  private static final int STATUS_FORBIDDEN = 403;
  private static final int STATUS_TOO_MANY_REQUESTS = 429;

  private final RestClient geminiRestClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiPriceCheckService(
      @Qualifier("geminiRestClient") RestClient geminiRestClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.geminiRestClient = geminiRestClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  public GroundedPriceCheckResult checkMaterialPrices(
      String apiKey, ShedProject project, String region) {
    String model = geminiProperties.textModel();
    PriceCheckInteractionRequest request =
        new PriceCheckInteractionRequest(
            model,
            PriceCheckPromptSupport.buildSystemInstruction(),
            PriceCheckPromptSupport.buildUserPrompt(project, region),
            List.of(new ToolConfig(GOOGLE_SEARCH_TOOL)),
            new JsonResponseFormat(
                TEXT_FORMAT_TYPE,
                MediaType.APPLICATION_JSON_VALUE,
                PriceCheckPromptSupport.buildResponseSchema()));
    try {
      String responseBody =
          geminiRestClient
              .post()
              .uri("/interactions")
              .header(API_KEY_HEADER, apiKey)
              .header(API_REVISION_HEADER, geminiProperties.apiRevision())
              .contentType(MediaType.APPLICATION_JSON)
              .body(request)
              .retrieve()
              .body(String.class);
      return PriceCheckResponseParser.parse(
          responseBody, project.getMaterials(), model, objectMapper);
    } catch (RestClientResponseException ex) {
      throwMappedResponseException(ex);
      throw new GeminiIntegrationException("Gemini material price check failed.", ex);
    } catch (RestClientException ex) {
      LOGGER.warn("Gemini price check API call failed: {}", ex.getClass().getSimpleName());
      throw new GeminiIntegrationException(
          "Unable to communicate with the Gemini API. Please try again later.", ex);
    }
  }

  private void throwMappedResponseException(RestClientResponseException ex) {
    int status = ex.getStatusCode().value();
    String upstreamMessage = sanitize(extractUpstreamErrorMessage(ex.getResponseBodyAsString()));
    logUpstreamError(status, upstreamMessage);
    String sentenceEnd = upstreamMessage.isEmpty() ? "." : ": " + upstreamMessage;
    if (status == STATUS_UNAUTHORIZED || status == STATUS_FORBIDDEN) {
      throw new GeminiInvalidKeyException(
          "Your Gemini API key was rejected by Google. Please verify your key in Gemini API Key"
              + " settings"
              + sentenceEnd,
          ex);
    }
    if (status == STATUS_TOO_MANY_REQUESTS) {
      throw new GeminiRateLimitException(
          "Gemini API rate limit or quota exceeded. Please wait and try again" + sentenceEnd, ex);
    }
    String detailSuffix = upstreamMessage.isEmpty() ? "" : ": " + upstreamMessage;
    throw new GeminiIntegrationException(
        "Gemini material price check failed (HTTP " + status + ")" + detailSuffix, ex);
  }

  private void logUpstreamError(int status, String upstreamMessage) {
    if (upstreamMessage.isEmpty()) {
      LOGGER.warn("Gemini price check API returned HTTP {}", status);
      return;
    }
    LOGGER.warn("Gemini price check API returned HTTP {}: {}", status, sanitize(upstreamMessage));
  }

  private String extractUpstreamErrorMessage(String responseBody) {
    if (responseBody.isBlank()) {
      return "";
    }
    try {
      JsonNode root = objectMapper.readTree(responseBody);
      String nested = root.path("error").path("message").asText("").trim();
      if (!nested.isEmpty()) {
        return nested;
      }
      return root.path("message").asText("").trim();
    } catch (JsonProcessingException parseEx) {
      return "";
    }
  }

  private String sanitize(String value) {
    return value.replace("\r", " ").replace("\n", " ");
  }

  record ToolConfig(String type) {}

  record JsonResponseFormat(
      String type, @JsonProperty("mime_type") String mimeType, Map<String, Object> schema) {}

  record PriceCheckInteractionRequest(
      String model,
      @JsonProperty("system_instruction") String systemInstruction,
      String input,
      List<ToolConfig> tools,
      @JsonProperty("response_format") JsonResponseFormat responseFormat) {}
}
