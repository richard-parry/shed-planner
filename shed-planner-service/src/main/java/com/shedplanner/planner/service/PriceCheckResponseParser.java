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

  static void addCitation(Map<String, PriceCitationDto> citations, String rawTitle, String rawUrl) {
    String url = PriceCheckPromptSupport.sanitizeUrl(rawUrl);
    if (!url.isEmpty()) {
      citations.putIfAbsent(url, new PriceCitationDto(resolveCitationTitle(rawTitle, url), url));
    }
  }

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

  private static String truncateSummary(String summary) {
    if (summary.isEmpty()) {
      return DEFAULT_SUMMARY;
    }
    return summary.length() <= MAX_SUMMARY_LENGTH
        ? summary
        : summary.substring(0, MAX_SUMMARY_LENGTH) + "...";
  }
}
