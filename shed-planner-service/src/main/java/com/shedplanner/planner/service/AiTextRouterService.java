package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.service.AiProviderType.ResolvedAiProvider;
import com.shedplanner.planner.service.AiTextProvider.AiTextRequest;
import com.shedplanner.planner.service.AiTextProvider.AiTextResponse;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Routes structured JSON AI requests to Gemini or LocalAI based on user settings. */
@Service
@RequiredArgsConstructor
public class AiTextRouterService {

  private static final Logger LOGGER = LoggerFactory.getLogger(AiTextRouterService.class);

  private final GeminiSettingsService geminiSettingsService;
  private final GeminiTextService geminiTextService;
  private final LocalAiTextService localAiTextService;
  private final ObjectMapper objectMapper;

  /**
   * Resolves the active AI provider for an owner, executes a structured-JSON prompt, and parses the
   * resulting JSON object.
   *
   * <p>Used by AI planning and advisory features that expect schema-constrained JSON output without
   * duplicating provider routing or parsing logic. Resolves the effective provider and optional
   * Gemini API key via {@code geminiSettingsService.resolveProvider}, builds an {@link
   * AiTextRequest} with an empty chat history, dispatches to {@code geminiTextService} or {@code
   * localAiTextService}, logs the sanitized operation and provider name, and parses the raw text
   * into a {@link JsonNode} via {@link AiJsonParseSupport#parseJsonObject}.
   *
   * @param ownerId the authenticated user or project owner identifier used to resolve AI settings
   * @param systemInstruction the system-level instruction guiding model behavior and output format
   * @param userPrompt the user prompt payload to evaluate
   * @param jsonSchema the JSON schema map constraining the response structure, or {@code null}
   * @param operationName a short diagnostic label describing the calling AI operation
   * @return an {@link AiJsonResult} containing the parsed JSON object, provider name, and model
   *     name
   */
  @SuppressWarnings("PMD.UseObjectForClearerAPI")
  public AiJsonResult generateJson(
      String ownerId,
      String systemInstruction,
      String userPrompt,
      Map<String, Object> jsonSchema,
      String operationName) {
    return generateJson(ownerId, systemInstruction, userPrompt, jsonSchema, operationName, null);
  }

  /**
   * Resolves the active AI provider (with optional per-request override), executes a
   * structured-JSON prompt, and parses the resulting JSON object.
   *
   * @param ownerId the authenticated user or project owner identifier used to resolve AI settings
   * @param systemInstruction the system-level instruction guiding model behavior and output format
   * @param userPrompt the user prompt payload to evaluate
   * @param jsonSchema the JSON schema map constraining the response structure, or {@code null}
   * @param operationName a short diagnostic label describing the calling AI operation
   * @param providerOverride optional per-request provider override ({@code GEMINI}, {@code
   *     LOCALAI}, or {@code AUTO})
   * @return an {@link AiJsonResult} containing the parsed JSON object, provider name, and model
   *     name
   */
  @SuppressWarnings({"PMD.UseObjectForClearerAPI", "PMD.ExcessiveParameterList"})
  public AiJsonResult generateJson(
      String ownerId,
      String systemInstruction,
      String userPrompt,
      Map<String, Object> jsonSchema,
      String operationName,
      String providerOverride) {
    ResolvedAiProvider resolved =
        providerOverride == null || providerOverride.isBlank()
            ? geminiSettingsService.resolveProvider(ownerId, operationName)
            : geminiSettingsService.resolveProvider(ownerId, operationName, providerOverride);
    AiTextRequest request =
        new AiTextRequest(
            resolved.geminiApiKey(),
            systemInstruction,
            List.of(),
            userPrompt,
            jsonSchema,
            operationName);
    LOGGER.info(
        "Executing {} via {}",
        sanitize(operationName),
        sanitize(resolved.provider().displayName()));
    AiTextResponse response =
        resolved.isGemini()
            ? geminiTextService.generateText(request)
            : localAiTextService.generateText(request);
    JsonNode parsed =
        AiJsonParseSupport.parseJsonObject(
            response.text(), objectMapper, resolved.provider(), operationName);
    return new AiJsonResult(parsed, response.providerName(), response.modelName());
  }

  /**
   * Strips CR and LF characters from log inputs to prevent log-injection / forged multi-line logs.
   *
   * <p>Used before logging caller-supplied operation names or provider labels. Replaces {@code \r}
   * and {@code \n} with single spaces and returns an empty string when {@code value} is {@code
   * null}.
   *
   * @param value the raw string to sanitize for single-line logging
   * @return the sanitized string, or {@code ""} if {@code value} is {@code null}
   */
  private String sanitize(String value) {
    return value == null ? "" : value.replace("\r", " ").replace("\n", " ");
  }

  public record AiJsonResult(JsonNode root, String providerName, String modelName) {}
}
