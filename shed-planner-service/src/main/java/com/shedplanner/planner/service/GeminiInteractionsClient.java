package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * Shared internal HTTP client for calling the Gemini Interactions API with consistent headers,
 * sanitized error logging, and exception mapping.
 */
@Component
class GeminiInteractionsClient {

  private static final Logger LOGGER = LoggerFactory.getLogger(GeminiInteractionsClient.class);
  private static final String INTERACTIONS_PATH = "/interactions";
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

  GeminiInteractionsClient(
      @Qualifier("geminiRestClient") RestClient geminiRestClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.geminiRestClient = geminiRestClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  String postInteraction(String apiKey, Object requestBody, String operationName) {
    return postInteraction(apiKey, requestBody, operationName, false);
  }

  String postInteraction(
      String apiKey, Object requestBody, String operationName, boolean detectExpiredInteraction) {
    try {
      return geminiRestClient
          .post()
          .uri(INTERACTIONS_PATH)
          .header(API_KEY_HEADER, apiKey)
          .header(API_REVISION_HEADER, geminiProperties.apiRevision())
          .contentType(MediaType.APPLICATION_JSON)
          .body(requestBody)
          .retrieve()
          .body(String.class);
    } catch (RestClientResponseException ex) {
      throw toMappedException(ex, operationName, detectExpiredInteraction);
    } catch (RestClientException ex) {
      LOGGER.warn("{} call failed: {}", sanitize(operationName), ex.getClass().getSimpleName());
      throw new GeminiIntegrationException(
          "Unable to communicate with the Gemini API. Please try again later.", ex);
    }
  }

  private GeminiIntegrationException toMappedException(
      RestClientResponseException ex, String operationName, boolean detectExpiredInteraction) {
    int status = ex.getStatusCode().value();
    String upstreamMessage = sanitize(extractUpstreamErrorMessage(ex.getResponseBodyAsString()));
    logUpstreamError(operationName, status, upstreamMessage);
    throwForAuthOrRateLimit(status, upstreamMessage, ex);
    if (detectExpiredInteraction && isInteractionMissingStatus(status)) {
      return new GeminiInteractionExpiredException(
          "Previous Gemini build coach interaction expired or could not be found"
              + formatSentenceEnd(upstreamMessage),
          ex);
    }
    String detailSuffix = upstreamMessage.isEmpty() ? "" : ": " + upstreamMessage;
    return new GeminiIntegrationException(
        operationName + " failed (HTTP " + status + ")" + detailSuffix, ex);
  }

  private void throwForAuthOrRateLimit(
      int status, String upstreamMessage, RestClientResponseException ex) {
    String sentenceEnd = formatSentenceEnd(upstreamMessage);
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
  }

  private String formatSentenceEnd(String upstreamMessage) {
    return upstreamMessage.isEmpty() ? "." : ": " + upstreamMessage;
  }

  private boolean isInteractionMissingStatus(int status) {
    return status == STATUS_BAD_REQUEST || status == STATUS_NOT_FOUND;
  }

  private void logUpstreamError(String operationName, int status, String upstreamMessage) {
    String safeOperation = sanitize(operationName);
    String safeMessage = sanitize(upstreamMessage);
    if (safeMessage.isEmpty()) {
      LOGGER.warn("{} returned HTTP {}", safeOperation, status);
      return;
    }
    LOGGER.warn("{} returned HTTP {}: {}", safeOperation, status, safeMessage);
  }

  private String extractUpstreamErrorMessage(String responseBody) {
    if (responseBody == null || responseBody.isBlank()) {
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
    return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
  }
}
