package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Maps parsed Gemini material price entries onto project materials with static fallbacks. */
final class PriceCheckComparisonMapper {

  private static final String MATERIAL_NAME_FIELD = "materialName";
  private static final String LIVE_UNIT_PRICE_FIELD = "liveUnitPriceGbp";
  private static final String LIVE_TOTAL_COST_FIELD = "liveTotalCostGbp";
  private static final String SUPPLIER_NAME_FIELD = "supplierName";
  private static final String SOURCE_URL_FIELD = "sourceUrl";
  private static final String NOTES_FIELD = "notes";
  private static final String DEFAULT_FALLBACK_NOTE =
      "Live quote unavailable; static estimate retained";
  static final int PRICE_SCALE = 2;

  private PriceCheckComparisonMapper() {}

  /**
   * Maps parsed Gemini live-price JSON entries onto the project's material list and records any
   * discovered source citations.
   *
   * <p>Collects elements from {@code modelItemsNode} (when it is a JSON array) into both an ordered
   * list and a first-wins map keyed by trimmed lowercase {@code materialName}, then matches each
   * {@code MaterialItem} via {@code findMatchedItem} and builds its comparison DTO via {@code
   * toComparison}.
   *
   * @param projectMaterials static bill of materials from the shed project
   * @param modelItemsNode JSON node expected to contain the model's {@code items} array
   * @param citations mutable URL-keyed citation map updated with valid supplier source URLs
   * @return ordered list of material price comparisons corresponding to {@code projectMaterials}
   */
  static List<MaterialPriceComparisonDto> mapComparisons(
      List<MaterialItem> projectMaterials,
      JsonNode modelItemsNode,
      Map<String, PriceCitationDto> citations) {
    List<JsonNode> modelItems = new ArrayList<>();
    Map<String, JsonNode> byName = new LinkedHashMap<>();
    if (modelItemsNode.isArray()) {
      for (JsonNode node : modelItemsNode) {
        modelItems.add(node);
        String key = node.path(MATERIAL_NAME_FIELD).asText("").trim().toLowerCase(Locale.ROOT);
        if (!key.isEmpty()) {
          byName.putIfAbsent(key, node);
        }
      }
    }
    List<MaterialPriceComparisonDto> results = new ArrayList<>(projectMaterials.size());
    for (int i = 0; i < projectMaterials.size(); i++) {
      MaterialItem material = projectMaterials.get(i);
      JsonNode matched = findMatchedItem(material.getName(), i, byName, modelItems);
      results.add(toComparison(material, matched, citations));
    }
    return results;
  }

  /**
   * Finds the JSON price entry matching a project material by normalized name or positional index.
   *
   * <p>Attempts an exact case-insensitive lookup in {@code byName} using the trimmed material name
   * first; if absent, falls back to {@code modelItems.get(index)} when {@code index} is within
   * bounds, or returns {@code null}.
   *
   * @param materialName name of the project material to match
   * @param index zero-based index of the material in the project's material list
   * @param byName map of model response items keyed by trimmed lowercase {@code materialName}
   * @param modelItems ordered list of model response items for positional fallback
   * @return matched JSON node, or {@code null} if no match exists
   */
  private static JsonNode findMatchedItem(
      String materialName, int index, Map<String, JsonNode> byName, List<JsonNode> modelItems) {
    String key = materialName == null ? "" : materialName.trim().toLowerCase(Locale.ROOT);
    JsonNode exact = byName.get(key);
    if (exact != null) {
      return exact;
    }
    return index < modelItems.size() ? modelItems.get(index) : null;
  }

  /**
   * Converts a project material and an optional matched Gemini JSON entry into a {@code
   * MaterialPriceComparisonDto}, falling back to static estimates when live pricing is missing.
   *
   * <p>Delegates to {@code fallbackComparison} when {@code matched} is {@code null}. Otherwise
   * parses positive {@code liveUnitPriceGbp} and {@code liveTotalCostGbp}, computes a missing total
   * from {@code unitPrice * quantity} or reverts to {@code staticTotal} with {@code
   * DEFAULT_FALLBACK_NOTE} if neither is positive, derives missing unit prices via {@code
   * deriveUnitPrice}, defaults blank supplier names to the project's suggested supplier, sanitizes
   * and registers {@code sourceUrl} in {@code citations}, and computes {@code totalCost -
   * staticTotal}.
   *
   * @param material project material item being priced
   * @param matched matched JSON entry from the Gemini response, or {@code null}
   * @param citations mutable citation map updated via {@code PriceCheckResponseParser.addCitation}
   * @return populated material price comparison DTO
   */
  private static MaterialPriceComparisonDto toComparison(
      MaterialItem material, JsonNode matched, Map<String, PriceCitationDto> citations) {
    BigDecimal quantity = material.getQuantity();
    BigDecimal staticTotal = scaleMoney(material.getEstimatedCost());
    if (matched == null) {
      return fallbackComparison(material, staticTotal);
    }

    BigDecimal unitPrice = parsePositiveMoney(matched.path(LIVE_UNIT_PRICE_FIELD));
    BigDecimal totalCost = parsePositiveMoney(matched.path(LIVE_TOTAL_COST_FIELD));
    String notes = matched.path(NOTES_FIELD).asText("").trim();
    if (totalCost == null && unitPrice != null) {
      totalCost = unitPrice.multiply(quantity).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }
    if (totalCost == null) {
      totalCost = staticTotal;
      unitPrice = deriveUnitPrice(staticTotal, quantity);
      notes = notes.isEmpty() ? DEFAULT_FALLBACK_NOTE : notes;
    } else if (unitPrice == null) {
      unitPrice = deriveUnitPrice(totalCost, quantity);
    }

    String supplier = matched.path(SUPPLIER_NAME_FIELD).asText("").trim();
    if (supplier.isEmpty()) {
      supplier = material.getSuggestedSupplier();
    }
    String sourceUrl =
        PriceCheckPromptSupport.sanitizeUrl(matched.path(SOURCE_URL_FIELD).asText(""));
    PriceCheckResponseParser.addCitation(citations, supplier, sourceUrl);
    BigDecimal difference =
        totalCost.subtract(staticTotal).setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    return new MaterialPriceComparisonDto(
        material.getName(),
        quantity,
        material.getUnit(),
        staticTotal,
        material.getSuggestedSupplier(),
        unitPrice,
        totalCost,
        difference,
        supplier,
        sourceUrl,
        notes);
  }

  /**
   * Builds a fallback comparison DTO that preserves the static estimate when no live price quote is
   * available.
   *
   * <p>Sets live unit and total prices equal to the static values, sets the price difference to
   * {@code 0.00}, keeps the suggested supplier with an empty URL, and sets notes to {@code
   * DEFAULT_FALLBACK_NOTE}.
   *
   * @param material project material item
   * @param staticTotal static estimated total scaled to {@code PRICE_SCALE}
   * @return fallback {@code MaterialPriceComparisonDto}
   */
  private static MaterialPriceComparisonDto fallbackComparison(
      MaterialItem material, BigDecimal staticTotal) {
    return new MaterialPriceComparisonDto(
        material.getName(),
        material.getQuantity(),
        material.getUnit(),
        staticTotal,
        material.getSuggestedSupplier(),
        deriveUnitPrice(staticTotal, material.getQuantity()),
        staticTotal,
        BigDecimal.ZERO.setScale(PRICE_SCALE, RoundingMode.HALF_UP),
        material.getSuggestedSupplier(),
        "",
        DEFAULT_FALLBACK_NOTE);
  }

  /**
   * Parses a JSON field into a strictly positive GBP {@code BigDecimal} scaled to {@code
   * PRICE_SCALE} decimal places.
   *
   * <p>Returns {@code null} for null or missing nodes, reads numeric nodes directly or trims and
   * parses text nodes, and returns the scaled value ({@code RoundingMode.HALF_UP}) only when {@code
   * value > 0}, returning {@code null} for non-positive or unparseable values.
   *
   * @param node JSON node containing a numeric or string monetary amount
   * @return positive scaled {@code BigDecimal}, or {@code null} if missing, non-positive, or
   *     invalid
   */
  private static BigDecimal parsePositiveMoney(JsonNode node) {
    if (node == null || node.isMissingNode() || node.isNull()) {
      return null;
    }
    try {
      BigDecimal value =
          node.isNumber() ? node.decimalValue() : new BigDecimal(node.asText("").trim());
      return value.compareTo(BigDecimal.ZERO) > 0
          ? value.setScale(PRICE_SCALE, RoundingMode.HALF_UP)
          : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /**
   * Derives a per-unit price by dividing a total cost by a material quantity.
   *
   * <p>Returns {@code total} unchanged when {@code quantity} is {@code null} or non-positive;
   * otherwise divides {@code total} by {@code quantity} rounded to {@code PRICE_SCALE} decimal
   * places using {@code RoundingMode.HALF_UP}.
   *
   * @param total total monetary cost
   * @param quantity material quantity
   * @return derived unit price scaled to {@code PRICE_SCALE}
   */
  private static BigDecimal deriveUnitPrice(BigDecimal total, BigDecimal quantity) {
    if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
      return total;
    }
    return total.divide(quantity, PRICE_SCALE, RoundingMode.HALF_UP);
  }

  /**
   * Scales a nullable monetary amount to {@code PRICE_SCALE} (2) decimal places using {@code
   * RoundingMode.HALF_UP}.
   *
   * @param value monetary amount to scale, or {@code null} (treated as zero)
   * @return non-null scaled {@code BigDecimal}
   */
  private static BigDecimal scaleMoney(BigDecimal value) {
    return value == null
        ? BigDecimal.ZERO.setScale(PRICE_SCALE, RoundingMode.HALF_UP)
        : value.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
  }
}
