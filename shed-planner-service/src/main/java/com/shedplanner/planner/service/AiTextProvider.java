package com.shedplanner.planner.service;

import java.util.List;
import java.util.Map;

/** Shared contract for text and structured-JSON generation across Gemini and LocalAI providers. */
public interface AiTextProvider {

  /**
   * Generates a text or structured-JSON completion using the provider's configured model.
   *
   * <p>Used by routers and coach services to execute prompts uniformly against either Gemini or
   * LocalAI. Implementations translate {@code request} (system instruction, conversation history,
   * user prompt, and optional JSON schema) into provider-specific API calls and return the raw
   * generated text alongside model and provider metadata.
   *
   * @param request the provider-agnostic prompt, schema, credential, and operation payload
   * @return the generated text response with resolved model and provider identifiers
   */
  AiTextResponse generateText(AiTextRequest request);

  record AiChatMessage(String role, String content) {}

  record AiTextRequest(
      String apiKey,
      String systemInstruction,
      List<AiChatMessage> history,
      String userPrompt,
      Map<String, Object> jsonSchema,
      String operationName) {
    /**
     * Defensively copies mutable collections when constructing an {@link AiTextRequest}.
     *
     * <p>Replaces a {@code null} {@code history} with {@link List#of()} and wraps non-null {@code
     * history} and {@code jsonSchema} values via {@link List#copyOf} and {@link Map#copyOf} so the
     * request remains immutable across provider calls.
     */
    public AiTextRequest {
      history = history == null ? List.of() : List.copyOf(history);
      if (jsonSchema != null) {
        jsonSchema = Map.copyOf(jsonSchema);
      }
    }

    /**
     * Returns an unmodifiable copy of the optional JSON schema constraint for structured output.
     *
     * <p>Used by provider implementations to enforce schema-guided JSON responses without risking
     * caller mutation of the underlying map. Wraps non-null schemas with {@link Map#copyOf(Map)}
     * and preserves {@code null} when unconstrained text generation is requested.
     *
     * @return an unmodifiable copy of the JSON schema map, or {@code null} if none was supplied
     */
    @Override
    public Map<String, Object> jsonSchema() {
      return jsonSchema == null ? null : Map.copyOf(jsonSchema);
    }
  }

  record AiTextResponse(String text, String modelName, String providerName) {}
}
