package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

/** Resilient JSON extraction and reading helpers shared by Gemini and LocalAI text advisors. */
@SuppressWarnings("PMD.GodClass")
final class AiJsonParseSupport {

  private static final int SCALE_CURRENCY = 2;

  private AiJsonParseSupport() {}

  /**
   * Strips surrounding Markdown code fences and isolates the outer JSON object substring.
   *
   * <p>Used before JSON parsing because LLM responses frequently wrap JSON in {@code ```json}
   * fences or include leading/trailing prose. Returns an empty string for {@code null} input,
   * removes an opening {@code ```} line and trailing {@code ```} marker if present, and slices from
   * the first {@code '{'} to the last {@code '}'} when a valid brace span exists.
   *
   * @param raw raw text response returned by an AI provider
   * @return cleaned JSON object candidate string, or empty string if {@code raw} is {@code null}
   */
  static String stripMarkdownFences(String raw) {
    if (raw == null) {
      return "";
    }
    String trimmed = raw.trim();
    if (trimmed.startsWith("```")) {
      int firstNewline = trimmed.indexOf('\n');
      if (firstNewline >= 0) {
        trimmed = trimmed.substring(firstNewline + 1).trim();
      }
      if (trimmed.endsWith("```")) {
        trimmed = trimmed.substring(0, trimmed.length() - 3).trim();
      }
    }
    int startBrace = trimmed.indexOf('{');
    int endBrace = trimmed.lastIndexOf('}');
    if (startBrace >= 0 && endBrace > startBrace) {
      return trimmed.substring(startBrace, endBrace + 1).trim();
    }
    return trimmed;
  }

  /**
   * Parses a raw AI response string into a Jackson JSON object node.
   *
   * <p>Used by AI advisor services to validate and deserialize structured JSON responses uniformly.
   * Strips fences via {@link #stripMarkdownFences(String)}, rejects empty output or non-object JSON
   * nodes, parses using the provided {@link ObjectMapper}, and translates empty, non-object, or
   * malformed responses into provider-specific integration exceptions via {@code
   * integrationError(AiProviderType, String, Throwable)}.
   *
   * @param raw raw text returned by the AI provider
   * @param objectMapper Jackson mapper used to parse the cleaned JSON string
   * @param provider AI provider type used to choose the exception type and display name
   * @param operationName human-readable operation label included in error messages
   * @return parsed JSON object {@link JsonNode}
   * @throws GeminiIntegrationException when {@code provider} is not {@code LOCALAI} and parsing
   *     fails or yields an empty/non-object payload
   * @throws LocalAiIntegrationException when {@code provider} is {@code LOCALAI} and parsing fails
   *     or yields an empty/non-object payload
   */
  static JsonNode parseJsonObject(
      String raw, ObjectMapper objectMapper, AiProviderType provider, String operationName) {
    String cleaned = stripMarkdownFences(raw);
    if (cleaned.isEmpty()) {
      throw integrationError(provider, operationName + " returned an empty JSON response.", null);
    }
    try {
      JsonNode node = objectMapper.readTree(cleaned);
      if (node == null || !node.isObject()) {
        throw integrationError(provider, operationName + " did not return a JSON object.", null);
      }
      return node;
    } catch (JsonProcessingException ex) {
      throw integrationError(
          provider, "Unable to parse JSON response from " + provider.displayName() + ".", ex);
    }
  }

  /**
   * Constructs or throws a provider-appropriate integration exception.
   *
   * <p>Used by {@link #parseJsonObject(String, ObjectMapper, AiProviderType, String)} to emit a
   * {@link LocalAiIntegrationException} for {@link AiProviderType#LOCALAI} or a {@link
   * GeminiIntegrationException} for Gemini providers, preserving {@code cause} when non-null.
   *
   * @param provider AI provider that produced the failure
   * @param message descriptive error message
   * @param cause optional underlying exception, or {@code null}
   * @return a {@link GeminiIntegrationException} when {@code provider} is not {@code LOCALAI}
   * @throws LocalAiIntegrationException immediately when {@code provider} is {@code LOCALAI}
   */
  private static GeminiIntegrationException integrationError(
      AiProviderType provider, String message, Throwable cause) {
    if (provider == AiProviderType.LOCALAI) {
      throw cause == null
          ? new LocalAiIntegrationException(message)
          : new LocalAiIntegrationException(message, cause);
    }
    return cause == null
        ? new GeminiIntegrationException(message)
        : new GeminiIntegrationException(message, cause);
  }

  /**
   * Extracts a trimmed non-empty string field from a JSON node, or returns a fallback.
   *
   * <p>Used when reading optional or loosely typed text properties from AI JSON payloads. Returns
   * {@code fallback} if {@code node} is {@code null} or missing, if {@code field} is missing or
   * null, or if the trimmed text value is empty.
   *
   * @param node parent JSON object node
   * @param field property name to read
   * @param fallback default value returned when the field is absent, null, or blank
   * @return trimmed field text or {@code fallback}
   */
  static String text(JsonNode node, String field, String fallback) {
    if (node == null || node.isMissingNode()) {
      return fallback;
    }
    JsonNode value = node.path(field);
    if (value.isMissingNode() || value.isNull()) {
      return fallback;
    }
    String asText = value.asText("").trim();
    return asText.isEmpty() ? fallback : asText;
  }

  /**
   * Extracts an integer field from a JSON node, tolerating numeric strings and decimals.
   *
   * <p>Used when reading integer quantities or estimates from AI JSON output that may serialize
   * numbers as strings or floats. Returns {@code fallback} if {@code node} is {@code null}/missing
   * or the field is non-numeric; otherwise uses {@code asInt(fallback)} for JSON numbers or parses
   * and rounds {@code Double.parseDouble} for textual numbers, returning {@code fallback} on {@link
   * NumberFormatException}.
   *
   * @param node parent JSON object node
   * @param field property name to read
   * @param fallback default value returned when the field is absent or unparseable
   * @return parsed integer value or {@code fallback}
   */
  static int intValue(JsonNode node, String field, int fallback) {
    if (node == null || node.isMissingNode()) {
      return fallback;
    }
    JsonNode value = node.path(field);
    if (value.isNumber()) {
      return value.asInt(fallback);
    }
    if (value.isTextual()) {
      try {
        return (int) Math.round(Double.parseDouble(value.asText().trim()));
      } catch (NumberFormatException ex) {
        return fallback;
      }
    }
    return fallback;
  }

  /**
   * Extracts a boolean field from a JSON node, accepting native booleans and string tokens.
   *
   * <p>Used when parsing AI-generated boolean flags that may appear as {@code "true"}/{@code
   * "false"} or {@code "yes"}/{@code "no"} strings. Returns {@code fallback} when {@code node} is
   * {@code null}/missing or the value does not match a recognized boolean or string literal after
   * ASCII lowercasing via {@link UkPlanningInputs#normalizeAsciiLower(String)}.
   *
   * @param node parent JSON object node
   * @param field property name to read
   * @param fallback default value returned when the field is absent or unrecognized
   * @return parsed boolean value or {@code fallback}
   */
  static boolean boolValue(JsonNode node, String field, boolean fallback) {
    if (node == null || node.isMissingNode()) {
      return fallback;
    }
    JsonNode value = node.path(field);
    if (value.isBoolean()) {
      return value.asBoolean(fallback);
    }
    if (value.isTextual()) {
      String lower = UkPlanningInputs.normalizeAsciiLower(value.asText());
      if ("true".equals(lower) || "yes".equals(lower)) {
        return true;
      }
      if ("false".equals(lower) || "no".equals(lower)) {
        return false;
      }
    }
    return fallback;
  }

  /**
   * Extracts a currency-scaled {@link BigDecimal} field from a JSON node.
   *
   * <p>Used to parse monetary estimates from AI JSON responses that may include GBP symbols or
   * thousands commas. Rounds JSON numbers to scale 2 using {@link RoundingMode#HALF_UP}, and for
   * textual values strips {@code "£"} and {@code ","} before parsing into a scale-2 {@link
   * BigDecimal}; returns {@code fallback} if {@code node} is {@code null}/missing, the cleaned text
   * is empty, or parsing throws {@link NumberFormatException}.
   *
   * @param node parent JSON object node
   * @param field property name to read
   * @param fallback default value returned when the field is absent, blank, or unparseable
   * @return currency-scaled {@link BigDecimal} or {@code fallback}
   */
  static BigDecimal decimalValue(JsonNode node, String field, BigDecimal fallback) {
    if (node == null || node.isMissingNode()) {
      return fallback;
    }
    JsonNode value = node.path(field);
    if (value.isNumber()) {
      return value.decimalValue().setScale(SCALE_CURRENCY, RoundingMode.HALF_UP);
    }
    if (value.isTextual()) {
      String cleaned = value.asText().replace("£", "").replace(",", "").trim();
      if (cleaned.isEmpty()) {
        return fallback;
      }
      try {
        return new BigDecimal(cleaned).setScale(SCALE_CURRENCY, RoundingMode.HALF_UP);
      } catch (NumberFormatException ex) {
        return fallback;
      }
    }
    return fallback;
  }

  /**
   * Extracts an immutable list of non-blank strings from a JSON array field.
   *
   * <p>Used to safely read string arrays such as recommendations, warnings, or steps from AI JSON
   * responses. Returns {@link List#of()} if {@code node} is {@code null}/missing or {@code field}
   * is not an array; otherwise trims each non-null element, skips empty strings, and returns an
   * unmodifiable copy via {@link List#copyOf(java.util.Collection)}.
   *
   * @param node parent JSON object node
   * @param field array property name to read
   * @return unmodifiable list of trimmed non-empty strings, or an empty list if absent
   */
  static List<String> stringList(JsonNode node, String field) {
    if (node == null || node.isMissingNode()) {
      return List.of();
    }
    JsonNode arr = node.path(field);
    if (!arr.isArray()) {
      return List.of();
    }
    List<String> result = new ArrayList<>();
    for (JsonNode item : arr) {
      if (item != null && !item.isNull()) {
        String val = item.asText("").trim();
        if (!val.isEmpty()) {
          result.add(val);
        }
      }
    }
    return List.copyOf(result);
  }
}
