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

  private static JsonNode findMatchedItem(
      String materialName, int index, Map<String, JsonNode> byName, List<JsonNode> modelItems) {
    String key = materialName == null ? "" : materialName.trim().toLowerCase(Locale.ROOT);
    JsonNode exact = byName.get(key);
    if (exact != null) {
      return exact;
    }
    return index < modelItems.size() ? modelItems.get(index) : null;
  }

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

  private static BigDecimal deriveUnitPrice(BigDecimal total, BigDecimal quantity) {
    if (quantity == null || quantity.compareTo(BigDecimal.ZERO) <= 0) {
      return total;
    }
    return total.divide(quantity, PRICE_SCALE, RoundingMode.HALF_UP);
  }

  private static BigDecimal scaleMoney(BigDecimal value) {
    return value == null
        ? BigDecimal.ZERO.setScale(PRICE_SCALE, RoundingMode.HALF_UP)
        : value.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
  }
}
