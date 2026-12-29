package com.shedplanner.planner.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import com.shedplanner.planner.service.PriceCheckPromptSupport.GroundedPriceCheckResult;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Parses Gemini Interactions API responses for grounded UK material price checks. */
final class PriceCheckResponseParser {

  private static final String TYPE_KEY = "type";
  private static final String MODEL_OUTPUT_STEP = "model_output";
  private static final String GOOGLE_SEARCH_CALL_STEP = "google_search_call";
  private static final String TEXT_CONTENT_TYPE = "text";
  private static final String URL_CITATION_TYPE = "url_citation";
  private static final String SUMMARY_FIELD = "summary";
  private static final String ITEMS_FIELD = "items";
  private static final String DEFAULT_SUMMARY = "Live UK material price check completed.";
  private static final String CODE_FENCE_PREFIX = "```";
  private static final int MAX_SUMMARY_LENGTH = 1950;

  private PriceCheckResponseParser() {}

  /**
   * Parses a raw Gemini Interactions API response body into a {@code GroundedPriceCheckResult}.
   *
   * <p>Rejects null or blank responses with {@code GeminiIntegrationException}, parses the response
   * JSON tree via {@code objectMapper.readTree}, delegates step extraction and price mapping to
   * {@code parseSteps}, and wraps any {@code JsonProcessingException} in {@code
   * GeminiIntegrationException}.
   *
   * @param responseBody raw JSON response string returned by the Gemini Interactions API
   * @param projectMaterials project bill-of-materials items to match against live prices
   * @param modelName Gemini model identifier recorded on the resulting report
   * @param objectMapper Jackson mapper used to parse the outer and inner JSON payloads
   * @return structured price-check result with mapped comparisons, citations, and search queries
   * @throws GeminiIntegrationException if {@code responseBody} is empty, malformed, or lacks
   *     expected step content
   */
  static GroundedPriceCheckResult parse(
      String responseBody,
      List<MaterialItem> projectMaterials,
      String modelName,
      ObjectMapper objectMapper) {
    if (responseBody == null || responseBody.isBlank()) {
      throw new GeminiIntegrationException("Gemini API returned an empty response.");
    }
    try {
      return parseSteps(
          objectMapper.readTree(responseBody), projectMaterials, modelName, objectMapper);
    } catch (JsonProcessingException ex) {
      throw new GeminiIntegrationException("Unable to parse response from the Gemini API.", ex);
    }
  }

  /**
   * Extracts search queries, URL citations, structured payload JSON, and cost totals from the
   * {@code steps} array of a parsed Gemini Interactions response.
   *
   * <p>Verifies that {@code root.path("steps")} is a JSON array, collects queries, citations, and
   * output text via {@code extractSteps}, strips optional Markdown code fences via {@code
   * stripCodeFence}, parses the inner JSON payload, truncates the summary via {@code
   * truncateSummary}, maps material comparisons via {@code
   * PriceCheckComparisonMapper.mapComparisons}, and sums static and live GBP totals scaled to
   * {@code PriceCheckComparisonMapper.PRICE_SCALE}.
   *
   * @param root parsed root JSON node of the Gemini Interactions response
   * @param projectMaterials project bill-of-materials items to compare
   * @param modelName Gemini model identifier recorded on the result
   * @param objectMapper Jackson mapper used to parse the extracted JSON payload
   * @return assembled {@code GroundedPriceCheckResult}
   * @throws JsonProcessingException if the extracted model text is not valid JSON
   * @throws GeminiIntegrationException if {@code steps} is not an array or no model text is found
   */
  private static GroundedPriceCheckResult parseSteps(
      JsonNode root,
      List<MaterialItem> projectMaterials,
      String modelName,
      ObjectMapper objectMapper)
      throws JsonProcessingException {
    JsonNode steps = root.path("steps");
    if (!steps.isArray()) {
      throw new GeminiIntegrationException(
          "Gemini API returned no steps for material price check.");
    }
    Set<String> searchQueries = new LinkedHashSet<>();
    Map<String, PriceCitationDto> citations = new LinkedHashMap<>();
    StringBuilder textBuilder = new StringBuilder();
    extractSteps(steps, searchQueries, citations, textBuilder);

    String rawJson = stripCodeFence(textBuilder.toString());
    if (rawJson.isBlank()) {
      throw new GeminiIntegrationException(
          "Gemini API returned no text content for material price check.");
    }
    JsonNode payload = objectMapper.readTree(rawJson);
    String summary = truncateSummary(payload.path(SUMMARY_FIELD).asText("").trim());
    List<MaterialPriceComparisonDto> comparisons =
        PriceCheckComparisonMapper.mapComparisons(
            projectMaterials, payload.path(ITEMS_FIELD), citations);

    int scale = PriceCheckComparisonMapper.PRICE_SCALE;
    BigDecimal staticTotal =
        comparisons.stream()
            .map(MaterialPriceComparisonDto::staticEstimatedCost)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(scale, RoundingMode.HALF_UP);
    BigDecimal liveTotal =
        comparisons.stream()
            .map(MaterialPriceComparisonDto::liveTotalCost)
            .reduce(BigDecimal.ZERO, BigDecimal::add)
            .setScale(scale, RoundingMode.HALF_UP);
    BigDecimal diffTotal = liveTotal.subtract(staticTotal).setScale(scale, RoundingMode.HALF_UP);
    return new GroundedPriceCheckResult(
        modelName,
        summary,
        staticTotal,
        liveTotal,
        diffTotal,
        comparisons,
        List.copyOf(citations.values()),
        List.copyOf(searchQueries));
  }

  /**
   * Iterates over the Gemini response {@code steps} array and dispatches search and model output
   * steps to their respective extractors.
   *
   * <p>Routes {@code google_search_call} steps to {@code extractQueries} and {@code model_output}
   * steps to {@code extractModelOutput}, ignoring other step types.
   *
   * @param steps JSON array node representing response execution steps
   * @param searchQueries mutable set collecting unique search queries executed by Gemini
   * @param citations mutable URL-keyed map collecting grounded source citations
   * @param textBuilder buffer accumulating raw text fragments emitted by {@code model_output} steps
   */
  private static void extractSteps(
      JsonNode steps,
      Set<String> searchQueries,
      Map<String, PriceCitationDto> citations,
      StringBuilder textBuilder) {
    for (JsonNode step : steps) {
      String stepType = step.path(TYPE_KEY).asText("");
      if (GOOGLE_SEARCH_CALL_STEP.equals(stepType)) {
        extractQueries(step.path("arguments").path("queries"), searchQueries);
      } else if (MODEL_OUTPUT_STEP.equals(stepType)) {
        extractModelOutput(step.path("content"), citations, textBuilder);
      }
    }
  }

  /**
   * Extracts non-empty search query strings from a {@code google_search_call} step's {@code
   * queries} array.
   *
   * @param queriesNode JSON node expected to hold an array of query strings
   * @param searchQueries mutable set into which trimmed, non-empty queries are added
   */
  private static void extractQueries(JsonNode queriesNode, Set<String> searchQueries) {
    if (!queriesNode.isArray()) {
      return;
    }
    for (JsonNode queryNode : queriesNode) {
      String query = queryNode.asText("").trim();
      if (!query.isEmpty()) {
        searchQueries.add(query);
      }
    }
  }

  /**
   * Appends text fragments and extracts URL citation annotations from a {@code model_output} step's
   * {@code content} array.
   *
   * <p>For each item whose {@code type} equals {@code "text"}, appends its {@code text} value to
   * {@code textBuilder} and delegates its {@code annotations} node to {@code extractAnnotations}.
   *
   * @param content JSON node expected to contain an array of content items
   * @param citations mutable URL-keyed map collecting source citations
   * @param textBuilder buffer accumulating model output text
   */
  private static void extractModelOutput(
      JsonNode content, Map<String, PriceCitationDto> citations, StringBuilder textBuilder) {
    if (!content.isArray()) {
      return;
    }
    for (JsonNode item : content) {
      if (TEXT_CONTENT_TYPE.equals(item.path(TYPE_KEY).asText(""))) {
        textBuilder.append(item.path(TEXT_CONTENT_TYPE).asText(""));
        extractAnnotations(item.path("annotations"), citations);
      }
    }
  }

  /**
   * Extracts {@code url_citation} annotations from a model text content item and records them in
   * {@code citations}.
   *
   * @param annotations JSON node expected to hold an array of annotation objects
   * @param citations mutable URL-keyed map collecting sanitized {@code PriceCitationDto} entries
   */
  private static void extractAnnotations(
      JsonNode annotations, Map<String, PriceCitationDto> citations) {
    if (!annotations.isArray()) {
      return;
    }
    for (JsonNode annotation : annotations) {
      if (URL_CITATION_TYPE.equals(annotation.path(TYPE_KEY).asText(""))) {
        addCitation(
            citations, annotation.path("title").asText(""), annotation.path("url").asText(""));
      }
    }
  }

  /**
   * Sanitizes a citation URL and stores a {@code PriceCitationDto} in {@code citations} if the URL
   * is valid and not already present.
   *
   * <p>Filters {@code rawUrl} through {@code PriceCheckPromptSupport.sanitizeUrl} and resolves
   * blank titles via {@code resolveCitationTitle} before inserting with {@code putIfAbsent}.
   *
   * @param citations mutable URL-keyed citation map
   * @param rawTitle candidate source title or supplier name
   * @param rawUrl candidate source URL
   */
  static void addCitation(Map<String, PriceCitationDto> citations, String rawTitle, String rawUrl) {
    String url = PriceCheckPromptSupport.sanitizeUrl(rawUrl);
    if (!url.isEmpty()) {
      citations.putIfAbsent(url, new PriceCitationDto(resolveCitationTitle(rawTitle, url), url));
    }
  }

  /**
   * Resolves a human-readable citation title, falling back to the URL's host name or full URL when
   * no title is supplied.
   *
   * <p>Returns the trimmed {@code rawTitle} when non-empty; otherwise parses {@code url} via {@code
   * URI.create(url).getHost()} and returns the host if non-blank, falling back to {@code url} on
   * blank hosts or {@code IllegalArgumentException}.
   *
   * @param rawTitle candidate title string, may be {@code null} or blank
   * @param url sanitized HTTP/HTTPS URL
   * @return resolved display title for the citation
   */
  private static String resolveCitationTitle(String rawTitle, String url) {
    String trimmed = rawTitle == null ? "" : rawTitle.trim();
    if (!trimmed.isEmpty()) {
      return trimmed;
    }
    try {
      String host = URI.create(url).getHost();
      return host != null && !host.isBlank() ? host : url;
    } catch (IllegalArgumentException ex) {
      return url;
    }
  }

  /**
   * Strips leading and trailing Markdown code fences (such as {@code ```json ... ```}) from raw
   * model output text.
   *
   * <p>Trims {@code rawText} and, when it begins with {@code ```}, extracts the trimmed substring
   * between the first newline and the last {@code ```} delimiter if both exist.
   *
   * @param rawText concatenated model text output
   * @return unfenced trimmed text ready for JSON parsing
   */
  private static String stripCodeFence(String rawText) {
    String trimmed = rawText.trim();
    if (!trimmed.startsWith(CODE_FENCE_PREFIX)) {
      return trimmed;
    }
    int firstNewline = trimmed.indexOf('\n');
    int closingFence = trimmed.lastIndexOf(CODE_FENCE_PREFIX);
    return firstNewline >= 0 && closingFence > firstNewline
        ? trimmed.substring(firstNewline + 1, closingFence).trim()
        : trimmed;
  }

  /**
   * Normalizes an empty summary to {@code DEFAULT_SUMMARY} and truncates summaries exceeding {@code
   * MAX_SUMMARY_LENGTH} characters.
   *
   * @param summary trimmed summary text parsed from the model JSON payload
   * @return non-empty summary capped at {@code MAX_SUMMARY_LENGTH} characters plus {@code "..."}
   *     when truncated
   */
  private static String truncateSummary(String summary) {
    if (summary.isEmpty()) {
      return DEFAULT_SUMMARY;
    }
    return summary.length() <= MAX_SUMMARY_LENGTH
        ? summary
        : summary.substring(0, MAX_SUMMARY_LENGTH) + "...";
  }
}
