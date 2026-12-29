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

  /**
   * Posts a JSON request payload to the Gemini Interactions API without expired-interaction
   * detection.
   *
   * <p>Used by stateless Gemini callers such as image generation, design audit, and price checks.
   *
   * <p>Internally, it delegates to {@link #postInteraction(String, Object, String, boolean)} with
   * {@code detectExpiredInteraction = false}.
   *
   * @param apiKey user-supplied Gemini API key sent in the {@code x-goog-api-key} header
   * @param requestBody serializable request DTO written as JSON
   * @param operationName human-readable operation label used in logs and error messages
   * @return raw response body string returned by the Gemini Interactions API
   */
  String postInteraction(String apiKey, Object requestBody, String operationName) {
    return postInteraction(apiKey, requestBody, operationName, false);
  }

  /**
   * Posts a JSON request payload to the Gemini Interactions API with header configuration and
   * exception mapping.
   *
   * <p>Central HTTP transport used by all Gemini services to invoke {@code /interactions}
   * consistently while keeping API keys out of logs and translating HTTP errors into domain
   * exceptions.
   *
   * <p>Internally, it executes a {@code POST /interactions} request via {@code geminiRestClient}
   * with {@code x-goog-api-key}, {@code Api-Revision}, and {@code application/json} headers; HTTP
   * error responses are converted via {@link #toMappedException}, and transport-level {@link
   * RestClientException} failures are logged without payloads and wrapped in {@link
   * GeminiIntegrationException}.
   *
   * @param apiKey user-supplied Gemini API key sent in the {@code x-goog-api-key} header
   * @param requestBody serializable request DTO written as JSON
   * @param operationName human-readable operation label used in logs and error messages
   * @param detectExpiredInteraction {@code true} to map HTTP 400/404 responses to {@link
   *     GeminiInteractionExpiredException} for stateful coach turns
   * @return raw response body string returned by the Gemini Interactions API
   * @throws GeminiIntegrationException (or a specific subclass such as {@link
   *     GeminiInvalidKeyException}, {@link GeminiRateLimitException}, or {@link
   *     GeminiInteractionExpiredException}) if the upstream call fails
   */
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

  /**
   * Maps an upstream HTTP error response into the appropriate {@link GeminiIntegrationException}
   * subtype.
   *
   * <p>Used by {@link #postInteraction(String, Object, String, boolean)} when the Gemini API
   * returns a non-2xx HTTP status code.
   *
   * <p>Internally, it extracts and sanitizes the upstream error message, logs the status via {@link
   * #logUpstreamError}, delegates 401/403/429 handling to {@link #throwForAuthOrRateLimit}, returns
   * {@link GeminiInteractionExpiredException} when {@code detectExpiredInteraction} is set for
   * 400/404 responses, and otherwise returns a generic {@link GeminiIntegrationException}.
   *
   * @param ex HTTP response exception thrown by Spring {@code RestClient}
   * @param operationName human-readable operation label for logs and messages
   * @param detectExpiredInteraction whether 400/404 should be treated as an expired interaction
   * @return mapped {@link GeminiIntegrationException} for non-auth/rate-limit statuses
   * @throws GeminiInvalidKeyException if the upstream status is 401 or 403
   * @throws GeminiRateLimitException if the upstream status is 429
   */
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

  /**
   * Throws dedicated exceptions for authentication/authorization failures and rate-limit responses.
   *
   * <p>Used by {@link #toMappedException} so the UI can distinguish invalid API keys and quota
   * limits from general integration failures.
   *
   * <p>Internally, it throws {@link GeminiInvalidKeyException} for HTTP {@code 401} or {@code 403}
   * and {@link GeminiRateLimitException} for HTTP {@code 429}, appending the sanitized upstream
   * message if non-empty.
   *
   * @param status HTTP status code from the upstream response
   * @param upstreamMessage sanitized upstream error detail, possibly empty
   * @param ex original {@link RestClientResponseException} preserved as the cause
   * @throws GeminiInvalidKeyException when {@code status} is {@code 401} or {@code 403}
   * @throws GeminiRateLimitException when {@code status} is {@code 429}
   */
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

  /**
   * Formats the trailing suffix of a user-facing error sentence from an optional upstream message.
   *
   * <p>Used by exception mapping helpers to avoid trailing colons when no upstream error detail is
   * available.
   *
   * <p>Internally, it returns {@code "."} when {@code upstreamMessage} is empty and {@code ": " +
   * upstreamMessage} otherwise.
   *
   * @param upstreamMessage sanitized upstream error detail, possibly empty
   * @return sentence-ending punctuation or colon-prefixed detail
   */
  private String formatSentenceEnd(String upstreamMessage) {
    return upstreamMessage.isEmpty() ? "." : ": " + upstreamMessage;
  }

  /**
   * Checks whether an HTTP status code indicates a missing or expired server-side interaction ID.
   *
   * <p>Used by {@link #toMappedException} during multi-turn build coach requests to trigger
   * history-replay fallback.
   *
   * <p>Internally, it returns {@code true} for HTTP {@code 400} (Bad Request) and {@code 404} (Not
   * Found).
   *
   * @param status HTTP status code returned by the Gemini Interactions API
   * @return {@code true} if the status indicates an invalid or expired interaction reference
   */
  private boolean isInteractionMissingStatus(int status) {
    return status == STATUS_BAD_REQUEST || status == STATUS_NOT_FOUND;
  }

  /**
   * Logs an upstream HTTP error at WARN level with log-injection sanitization.
   *
   * <p>Used by {@link #toMappedException} to record diagnostic status and error text without
   * exposing request credentials or raw newlines.
   *
   * <p>Internally, it sanitizes both {@code operationName} and {@code upstreamMessage} by stripping
   * CR/LF characters and omits the message suffix when {@code safeMessage} is empty.
   *
   * @param operationName human-readable operation label
   * @param status HTTP status code returned by Gemini
   * @param upstreamMessage extracted upstream error message, possibly empty
   */
  private void logUpstreamError(String operationName, int status, String upstreamMessage) {
    String safeOperation = sanitize(operationName);
    String safeMessage = sanitize(upstreamMessage);
    if (safeMessage.isEmpty()) {
      LOGGER.warn("{} returned HTTP {}", safeOperation, status);
      return;
    }
    LOGGER.warn("{} returned HTTP {}: {}", safeOperation, status, safeMessage);
  }

  /**
   * Extracts a concise error message from a Gemini JSON error response body.
   *
   * <p>Used by {@link #toMappedException} to enrich logs and user-facing error messages when Gemini
   * returns structured JSON error details.
   *
   * <p>Internally, it returns an empty string for blank bodies or invalid JSON, and checks {@code
   * error.message} first before falling back to a top-level {@code message} field.
   *
   * @param responseBody raw HTTP error body string from Gemini
   * @return extracted trimmed error message, or an empty string if unavailable
   */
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

  /**
   * Strips carriage returns and newlines from a string before logging or displaying it.
   *
   * <p>Used across error logging and exception formatting to prevent multi-line log forging.
   *
   * <p>Internally, it returns an empty string for {@code null} inputs or replaces {@code '\r'} and
   * {@code '\n'} with spaces.
   *
   * @param value untrusted or external text value, possibly {@code null}
   * @return single-line sanitized string, never {@code null}
   */
  private String sanitize(String value) {
    return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
  }
}
