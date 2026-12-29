package com.shedplanner.planner.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.config.GeminiProperties;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

/** Gemini implementation of {@link AiTextProvider} using the Interactions API. */
@Service
public class GeminiTextService implements AiTextProvider {

  private static final String TEXT_FORMAT_TYPE = "text";

  private final GeminiInteractionsClient interactionsClient;
  private final GeminiProperties geminiProperties;
  private final ObjectMapper objectMapper;

  public GeminiTextService(
      GeminiInteractionsClient interactionsClient,
      GeminiProperties geminiProperties,
      ObjectMapper objectMapper) {
    this.interactionsClient = interactionsClient;
    this.geminiProperties = geminiProperties;
    this.objectMapper = objectMapper;
  }

  /**
   * Generates a text completion from the Google Gemini Interactions API.
   *
   * <p>Validates that {@code request.apiKey()} is non-null and non-blank, builds the combined
   * conversation input via {@link #buildInputWithHistory(AiTextRequest)}, attaches a {@link
   * JsonResponseFormat} when {@code request.jsonSchema()} is supplied, posts the {@link
   * GeminiTextInteractionRequest} via {@code interactionsClient}, and extracts the answer text
   * using {@link CoachPromptSupport#parseReply(String, String, ObjectMapper)}.
   *
   * @param request text generation request containing API key, system instruction, history, prompt,
   *     and optional JSON schema
   * @return normalized {@link AiTextResponse} holding the generated text, model name, and Gemini
   *     provider display name
   * @throws GeminiKeyNotConfiguredException if {@code request.apiKey()} is {@code null} or blank
   */
  @Override
  public AiTextResponse generateText(AiTextRequest request) {
    if (request.apiKey() == null || request.apiKey().isBlank()) {
      throw new GeminiKeyNotConfiguredException(
          "No Gemini API key configured for your account. Add your key in AI Settings.");
    }
    String model = geminiProperties.textModel();
    String input = buildInputWithHistory(request);
    JsonResponseFormat format =
        request.jsonSchema() == null
            ? null
            : new JsonResponseFormat(
                TEXT_FORMAT_TYPE, MediaType.APPLICATION_JSON_VALUE, request.jsonSchema());
    String operation =
        request.operationName() == null || request.operationName().isBlank()
            ? "Gemini text request"
            : request.operationName();

    GeminiTextInteractionRequest payload =
        new GeminiTextInteractionRequest(model, request.systemInstruction(), input, format);
    String responseBody =
        interactionsClient.postInteraction(request.apiKey(), payload, operation, false);
    String text = CoachPromptSupport.parseReply(responseBody, model, objectMapper).answerText();
    return new AiTextResponse(text, model, AiProviderType.GEMINI.displayName());
  }

  /**
   * Formats the prompt input by prepending prior chat turns when conversation history is present.
   *
   * <p>Returns {@code request.userPrompt()} directly when {@code request.history()} is empty;
   * otherwise builds a {@code "Conversation history:\n"} block listing each message's role and
   * content followed by a blank line and {@code request.userPrompt()}.
   *
   * @param request text request holding optional conversation history and current user prompt
   * @return plain prompt string when history is empty, or history-prefixed prompt string
   */
  private String buildInputWithHistory(AiTextRequest request) {
    if (request.history().isEmpty()) {
      return request.userPrompt();
    }
    StringBuilder builder = new StringBuilder(128);
    builder.append("Conversation history:\n");
    for (AiChatMessage message : request.history()) {
      builder.append(message.role()).append(": ").append(message.content()).append('\n');
    }
    builder.append('\n').append(request.userPrompt());
    return builder.toString();
  }

  record JsonResponseFormat(
      String type, @JsonProperty("mime_type") String mimeType, Map<String, Object> schema) {}

  @JsonInclude(JsonInclude.Include.NON_NULL)
  record GeminiTextInteractionRequest(
      String model,
      @JsonProperty("system_instruction") String systemInstruction,
      String input,
      @JsonProperty("response_format") JsonResponseFormat responseFormat) {}
}
