package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import com.shedplanner.planner.service.CoachPromptSupport.CoachReply;
import com.shedplanner.planner.service.CoachPromptSupport.CoachTurnRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Service
public class GeminiCoachService {

  private static final Logger LOGGER = LoggerFactory.getLogger(GeminiCoachService.class);
  private static final String API_KEY_HEADER = "x-goog-api-key";
  private static final String API_REVISION_HEADER = "Api-Revision";
  private static final int STATUS_BAD_REQUEST = 400;
  private static final int STATUS_UNAUTHORIZED = 401;
  private static final int STATUS_FORBIDDEN = 403;
  private static final int STATUS_NOT_FOUND = 404;
  private static final int STATUS_TOO_MANY_REQUESTS = 429;

  private final RestClient geminiRestClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiCoachService(
      @Qualifier("geminiRestClient") RestClient geminiRestClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.geminiRestClient = geminiRestClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  public CoachReply askCoach(CoachTurnRequest turn) {
    String model = geminiProperties.textModel();
    String effectivePrevId = normalizePrevId(turn.previousInteractionId());
    CoachInteractionRequest request =
        new CoachInteractionRequest(
            model, turn.systemInstruction(), turn.input(), effectivePrevId, true);
    try {
      String responseBody =
          geminiRestClient
              .post()
              .uri("/interactions")
              .header(API_KEY_HEADER, turn.apiKey())
              .header(API_REVISION_HEADER, geminiProperties.apiRevision())
              .contentType(MediaType.APPLICATION_JSON)
              .body(request)
              .retrieve()
              .body(String.class);
      return CoachPromptSupport.parseReply(responseBody, model, objectMapper);
    } catch (RestClientResponseException ex) {
      throwMappedResponseException(ex, effectivePrevId != null);
      throw new GeminiIntegrationException("Gemini build coach request failed.", ex);
    } catch (RestClientException ex) {
      LOGGER.warn("Gemini build coach API call failed: {}", ex.getClass().getSimpleName());
      throw new GeminiIntegrationException(
          "Unable to communicate with the Gemini API. Please try again later.", ex);
    }
  }

  private void throwMappedResponseException(
      RestClientResponseException ex, boolean hasPreviousInteraction) {
    int status = ex.getStatusCode().value();
    String upstreamMessage = sanitize(extractUpstreamErrorMessage(ex.getResponseBodyAsString()));
    logUpstreamError(status, upstreamMessage);
    String sentenceEnd = upstreamMessage.isEmpty() ? "." : ": " + upstreamMessage;
    throwForKnownStatus(status, sentenceEnd, hasPreviousInteraction, ex);
    String detailSuffix = upstreamMessage.isEmpty() ? "" : ": " + upstreamMessage;
    throw new GeminiIntegrationException(
        "Gemini build coach request failed (HTTP " + status + ")" + detailSuffix, ex);
  }

  private void throwForKnownStatus(
      int status,
      String sentenceEnd,
      boolean hasPreviousInteraction,
      RestClientResponseException ex) {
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
    if (hasPreviousInteraction && isInteractionMissingStatus(status)) {
      throw new GeminiInteractionExpiredException(
          "Previous Gemini build coach interaction expired or could not be found" + sentenceEnd,
          ex);
    }
  }

  private boolean isInteractionMissingStatus(int status) {
    return status == STATUS_BAD_REQUEST || status == STATUS_NOT_FOUND;
  }

  private String normalizePrevId(String previousInteractionId) {
    return previousInteractionId == null || previousInteractionId.isBlank()
        ? null
        : previousInteractionId.trim();
  }

  private void logUpstreamError(int status, String upstreamMessage) {
    if (upstreamMessage.isEmpty()) {
      LOGGER.warn("Gemini build coach API returned HTTP {}", status);
      return;
    }
    LOGGER.warn("Gemini build coach API returned HTTP {}: {}", status, sanitize(upstreamMessage));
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

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record CoachInteractionRequest(
      String model,
      @JsonProperty("system_instruction") String systemInstruction,
      String input,
      @JsonProperty("previous_interaction_id") String previousInteractionId,
      boolean store) {}
}
