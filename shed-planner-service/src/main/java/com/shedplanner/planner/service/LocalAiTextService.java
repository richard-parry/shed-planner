package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.LocalAiProperties;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * LocalAI OpenAI-compatible {@code /v1/chat/completions} implementation of {@link AiTextProvider}.
 */
@Service
public class LocalAiTextService implements AiTextProvider {

  private static final Logger LOGGER = LoggerFactory.getLogger(LocalAiTextService.class);
  private static final String CHAT_COMPLETIONS_PATH = "/v1/chat/completions";
  private static final double STRUCTURED_TEMPERATURE = 0.2;
  private static final double CHAT_TEMPERATURE = 0.4;

  private final RestClient localAiRestClient;
  private final LocalAiProperties localAiProperties;
  private final ObjectMapper objectMapper;

  public LocalAiTextService(
      @Qualifier("localAiRestClient") RestClient localAiRestClient,
      LocalAiProperties localAiProperties,
      ObjectMapper objectMapper) {
    this.localAiRestClient = localAiRestClient;
    this.localAiProperties = localAiProperties;
    this.objectMapper = objectMapper;
  }

  /**
   * Generates a text or structured JSON response using LocalAI's {@code /v1/chat/completions} API.
   *
   * <p>Builds the message array via {@link #buildMessages(AiTextRequest)}, enables {@code
   * json_object} response formatting with temperature {@code 0.2} when {@code request.jsonSchema()}
   * is present (otherwise {@code 0.4} without response format), sends the POST request with an
   * optional Bearer token from {@code localAiProperties.apiKey()}, extracts the reply via {@link
   * #extractContent(String)}, and maps HTTP or connection failures into {@link
   * LocalAiIntegrationException}.
   *
   * @param request text generation request specifying instruction, history, user prompt, and
   *     optional JSON schema
   * @return {@link AiTextResponse} containing the generated text, LocalAI text model name, and
   *     LocalAI provider display name
   * @throws LocalAiIntegrationException if LocalAI returns an HTTP error, empty/invalid payload, or
   *     is unreachable
   */
  @Override
  public AiTextResponse generateText(AiTextRequest request) {
    List<ChatMessagePayload> messages = buildMessages(request);
    boolean structured = request.jsonSchema() != null;
    ResponseFormatPayload format = structured ? new ResponseFormatPayload("json_object") : null;
    double temperature = structured ? STRUCTURED_TEMPERATURE : CHAT_TEMPERATURE;
    ChatCompletionRequest body =
        new ChatCompletionRequest(localAiProperties.textModel(), messages, temperature, format);

    try {
      RestClient.RequestBodySpec spec =
          localAiRestClient
              .post()
              .uri(CHAT_COMPLETIONS_PATH)
              .contentType(MediaType.APPLICATION_JSON);
      String apiKey = localAiProperties.apiKey();
      if (apiKey != null && !apiKey.isBlank()) {
        spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim());
      }
      String responseBody = spec.body(body).retrieve().body(String.class);
      String text = extractContent(responseBody);
      return new AiTextResponse(
          text, localAiProperties.textModel(), AiProviderType.LOCALAI.displayName());
    } catch (RestClientResponseException ex) {
      throwMappedResponseException(ex, request.operationName());
      throw new LocalAiIntegrationException("LocalAI text generation failed.", ex);
    } catch (RestClientException ex) {
      LOGGER.warn("LocalAI text generation call failed: {}", ex.getClass().getSimpleName());
      throw new LocalAiIntegrationException(
          "Unable to communicate with LocalAI at "
              + localAiProperties.baseUrl()
              + ". Ensure the LocalAI Docker container is running and the text model ("
              + localAiProperties.textModel()
              + ") is loaded, or configure a Gemini API key in AI Settings.",
          ex);
    }
  }

  /**
   * Converts an {@link AiTextRequest} into an ordered list of OpenAI-compatible chat message
   * payloads.
   *
   * <p>Prepends a {@code "system"} message when {@code request.systemInstruction()} is non-null and
   * non-blank, appends every turn from {@code request.history()} preserving role and content, and
   * finishes with the current {@code "user"} prompt.
   *
   * @param request text generation request containing optional system instruction, history, and
   *     prompt
   * @return ordered list of {@link ChatMessagePayload} items ready for serialization
   */
  private List<ChatMessagePayload> buildMessages(AiTextRequest request) {
    List<ChatMessagePayload> messages = new ArrayList<>();
    if (request.systemInstruction() != null && !request.systemInstruction().isBlank()) {
      messages.add(new ChatMessagePayload("system", request.systemInstruction()));
    }
    for (AiChatMessage historyMsg : request.history()) {
      messages.add(new ChatMessagePayload(historyMsg.role(), historyMsg.content()));
    }
    messages.add(new ChatMessagePayload("user", request.userPrompt()));
    return messages;
  }

  /**
   * Parses the raw LocalAI chat-completion JSON body and extracts the assistant reply text.
   *
   * <p>Rejects null or blank responses with {@link LocalAiIntegrationException}, parses the body
   * via {@code objectMapper}, and delegates choice extraction to {@link
   * #extractFirstChoiceContent(JsonNode)}.
   *
   * @param responseBody raw JSON string returned by {@code /v1/chat/completions}
   * @return trimmed assistant message content
   * @throws LocalAiIntegrationException if the body is empty or cannot be parsed as JSON
   */
  private String extractContent(String responseBody) {
    if (responseBody == null || responseBody.isBlank()) {
      throw new LocalAiIntegrationException("LocalAI returned an empty text response.");
    }
    try {
      return extractFirstChoiceContent(objectMapper.readTree(responseBody));
    } catch (JsonProcessingException ex) {
      throw new LocalAiIntegrationException("Unable to parse text response from LocalAI.", ex);
    }
  }

  /**
   * Extracts the trimmed assistant message content from the first entry of {@code choices}.
   *
   * <p>Validates that {@code root.path("choices")} is a non-empty array and that {@code
   * choices.get(0).path("message").path("content")} trims to a non-empty string, throwing {@link
   * LocalAiIntegrationException} otherwise.
   *
   * @param root parsed JSON root node of the chat completion response
   * @return non-empty trimmed message content from the first choice
   * @throws LocalAiIntegrationException if {@code choices} is missing/empty or message content is
   *     blank
   */
  private String extractFirstChoiceContent(JsonNode root) {
    JsonNode choices = root.path("choices");
    if (!choices.isArray() || choices.isEmpty()) {
      throw new LocalAiIntegrationException(
          "LocalAI returned no choices. Ensure text model "
              + localAiProperties.textModel()
              + " is loaded.");
    }
    String content = choices.get(0).path("message").path("content").asText("").trim();
    if (content.isEmpty()) {
      throw new LocalAiIntegrationException(
          "LocalAI returned empty message content. Please try again.");
    }
    return content;
  }

  /**
   * Logs an HTTP error response from LocalAI and throws a contextual {@link
   * LocalAiIntegrationException}.
   *
   * <p>Sanitizes {@code operationName} (defaulting to {@code "LocalAI text generation"}) and the
   * parsed upstream error message from {@link #extractUpstreamError(String)}, logs a warning with
   * the HTTP status code, and throws {@link LocalAiIntegrationException} wrapping {@code ex}.
   *
   * @param ex HTTP response exception thrown by {@link RestClient}
   * @param operationName logical operation label for logs and user-facing error messages
   * @throws LocalAiIntegrationException always thrown with status code and sanitized upstream error
   */
  private void throwMappedResponseException(RestClientResponseException ex, String operationName) {
    int status = ex.getStatusCode().value();
    String safeOp =
        operationName == null || operationName.isBlank()
            ? "LocalAI text generation"
            : sanitizeForLog(operationName);
    String upstreamMessage = sanitizeForLog(extractUpstreamError(ex.getResponseBodyAsString()));
    if (upstreamMessage.isEmpty()) {
      LOGGER.warn("{} returned HTTP {}", safeOp, status);
      throw new LocalAiIntegrationException(safeOp + " failed (HTTP " + status + ")", ex);
    }
    LOGGER.warn("{} returned HTTP {}: {}", safeOp, status, upstreamMessage);
    throw new LocalAiIntegrationException(
        safeOp + " failed (HTTP " + status + "): " + upstreamMessage, ex);
  }

  /**
   * Extracts an upstream error message from a LocalAI JSON error payload.
   *
   * <p>Inspects {@code error.message} first and falls back to top-level {@code message}, returning
   * an empty string if the body is null/blank, invalid JSON, or omits both fields.
   *
   * @param responseBody raw HTTP error body returned by LocalAI
   * @return trimmed error message string, or empty string if unavailable
   */
  private String extractUpstreamError(String responseBody) {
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
    } catch (JsonProcessingException ex) {
      return "";
    }
  }

  /**
   * Neutralizes CR and LF characters in log strings to prevent log-forging.
   *
   * @param value input string, possibly {@code null}
   * @return empty string when {@code value} is {@code null}, otherwise {@code value} with {@code
   *     \r} and {@code \n} replaced by spaces
   */
  private String sanitizeForLog(String value) {
    return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
  }

  record ChatMessagePayload(String role, String content) {}

  record ResponseFormatPayload(String type) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record ChatCompletionRequest(
      String model,
      List<ChatMessagePayload> messages,
      double temperature,
      @JsonProperty("response_format") ResponseFormatPayload responseFormat) {}
}
