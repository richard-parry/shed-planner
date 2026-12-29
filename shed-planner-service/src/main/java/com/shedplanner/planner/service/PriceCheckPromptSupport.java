package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.MaterialPriceComparisonDto;
import com.shedplanner.planner.dto.PriceCitationDto;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Helper methods for building Gemini Google Search price-check prompts and schemas. */
final class PriceCheckPromptSupport {

  private static final String TYPE_KEY = "type";
  private static final String DESCRIPTION_KEY = "description";
  private static final String STRING_TYPE = "string";
  private static final String NUMBER_TYPE = "number";
  private static final String OBJECT_TYPE = "object";
  private static final String ARRAY_TYPE = "array";
  private static final String SUMMARY_FIELD = "summary";
  private static final String ITEMS_FIELD = "items";
  private static final String MATERIAL_NAME_FIELD = "materialName";
  private static final String LIVE_UNIT_PRICE_FIELD = "liveUnitPriceGbp";
  private static final String LIVE_TOTAL_COST_FIELD = "liveTotalCostGbp";
  private static final String SUPPLIER_NAME_FIELD = "supplierName";
  private static final String SOURCE_URL_FIELD = "sourceUrl";
  private static final String NOTES_FIELD = "notes";
  private static final int INITIAL_PROMPT_CAPACITY = 512;

  private PriceCheckPromptSupport() {}

  /**
   * Builds the system instruction guiding Gemini to perform Google Search-grounded UK material
   * price lookups.
   *
   * <p>Directs the model to act as a UK DIY quantity surveyor, query UK builders' merchants and DIY
   * retailers in GBP including VAT, emit one {@code items} entry per provided material with an
   * exact {@code materialName} match, and return realistic unit/total prices, supplier, URL, notes,
   * and an overall comparison summary.
   *
   * @return system instruction string for the Gemini price-check call
   */
  static String buildSystemInstruction() {
    return "You are a UK DIY quantity surveyor. Use Google Search to look up current UK retail"
        + " prices in GBP (including VAT) from UK builders' merchants and DIY retailers such as"
        + " Wickes, B&Q, Screwfix, Travis Perkins, Jewson, Toolstation, Selco, Roofing Megastore,"
        + " Ruby UK, eDecks, Decking Delivery, or Materials Market. Return exactly"
        + " one entry in `items` for each material provided, matching `materialName` exactly."
        + " Provide realistic `liveUnitPriceGbp` and `liveTotalCostGbp` numbers, the matched"
        + " `supplierName`, a direct `sourceUrl` (empty string if unavailable), concise `notes`,"
        + " and an overall `summary` comparing live UK pricing against the static estimate.";
  }

  /**
   * Builds the user prompt listing the shed project's target UK region and itemized materials for
   * live retail price comparison.
   *
   * <p>Iterates through {@code project.getMaterials()} and formats each item's index, name,
   * quantity, unit, static GBP estimate, and suggested supplier into a {@code StringBuilder},
   * concluding with an instruction to adhere strictly to the JSON schema.
   *
   * @param project shed project whose bill of materials is being price-checked
   * @param region target UK region string included for regional pricing context
   * @return formatted user prompt string
   */
  static String buildUserPrompt(ShedProject project, String region) {
    StringBuilder builder = new StringBuilder(INITIAL_PROMPT_CAPACITY);
    builder
        .append("Compare live UK retail prices (GBP inc. VAT) for shed project: ")
        .append(project.getName())
        .append("\nTarget region: ")
        .append(region)
        .append("\n\nProject materials:\n");
    List<MaterialItem> materials = project.getMaterials();
    for (int i = 0; i < materials.size(); i++) {
      MaterialItem item = materials.get(i);
      builder
          .append(i + 1)
          .append(". ")
          .append(item.getName())
          .append(" | Qty: ")
          .append(item.getQuantity())
          .append(' ')
          .append(item.getUnit())
          .append(" | Static Est. Total: £")
          .append(item.getEstimatedCost())
          .append(" | Suggested Supplier: ")
          .append(item.getSuggestedSupplier())
          .append('\n');
    }
    builder.append("\nRespond strictly following the provided JSON schema.");
    return builder.toString();
  }

  /**
   * Builds the structured JSON schema passed to Gemini for the grounded UK material price check.
   *
   * <p>Constructs an object schema requiring {@code summary} (string) and {@code items} (array of
   * objects), where each item object requires {@code materialName}, {@code liveUnitPriceGbp},
   * {@code liveTotalCostGbp}, {@code supplierName}, {@code sourceUrl}, and {@code notes}.
   *
   * @return root JSON schema map
   */
  static Map<String, Object> buildResponseSchema() {
    Map<String, Object> itemProperties = new LinkedHashMap<>();
    itemProperties.put(
        MATERIAL_NAME_FIELD,
        Map.of(TYPE_KEY, STRING_TYPE, DESCRIPTION_KEY, "Exact material name from the request."));
    itemProperties.put(
        LIVE_UNIT_PRICE_FIELD,
        Map.of(TYPE_KEY, NUMBER_TYPE, DESCRIPTION_KEY, "Current UK unit price in GBP inc. VAT."));
    itemProperties.put(
        LIVE_TOTAL_COST_FIELD,
        Map.of(
            TYPE_KEY,
            NUMBER_TYPE,
            DESCRIPTION_KEY,
            "Current UK total cost for the requested quantity in GBP inc. VAT."));
    itemProperties.put(
        SUPPLIER_NAME_FIELD,
        Map.of(TYPE_KEY, STRING_TYPE, DESCRIPTION_KEY, "Matched UK retailer or merchant name."));
    itemProperties.put(
        SOURCE_URL_FIELD,
        Map.of(
            TYPE_KEY,
            STRING_TYPE,
            DESCRIPTION_KEY,
            "Direct HTTPS URL for the price reference, or empty string if unavailable."));
    itemProperties.put(
        NOTES_FIELD,
        Map.of(
            TYPE_KEY,
            STRING_TYPE,
            DESCRIPTION_KEY,
            "Brief comparison or pack-size note for the UK buyer."));

    Map<String, Object> itemSchema = new LinkedHashMap<>();
    itemSchema.put(TYPE_KEY, OBJECT_TYPE);
    itemSchema.put("properties", itemProperties);
    itemSchema.put(
        "required",
        List.of(
            MATERIAL_NAME_FIELD,
            LIVE_UNIT_PRICE_FIELD,
            LIVE_TOTAL_COST_FIELD,
            SUPPLIER_NAME_FIELD,
            SOURCE_URL_FIELD,
            NOTES_FIELD));

    Map<String, Object> rootProperties = new LinkedHashMap<>();
    rootProperties.put(
        SUMMARY_FIELD,
        Map.of(
            TYPE_KEY,
            STRING_TYPE,
            DESCRIPTION_KEY,
            "Concise summary comparing live UK pricing against the static estimate."));
    rootProperties.put(ITEMS_FIELD, Map.of(TYPE_KEY, ARRAY_TYPE, "items", itemSchema));

    Map<String, Object> rootSchema = new LinkedHashMap<>();
    rootSchema.put(TYPE_KEY, OBJECT_TYPE);
    rootSchema.put("properties", rootProperties);
    rootSchema.put("required", List.of(SUMMARY_FIELD, ITEMS_FIELD));
    return rootSchema;
  }

  /**
   * Sanitizes a raw URL string so only HTTP or HTTPS URLs are retained.
   *
   * <p>Trims whitespace and checks case-insensitively for an {@code https://} or {@code http://}
   * prefix, returning an empty string when {@code rawUrl} is null, blank, or uses any other scheme.
   *
   * @param rawUrl candidate URL string returned by the model or annotation
   * @return trimmed HTTP/HTTPS URL, or {@code ""} if invalid or blank
   */
  static String sanitizeUrl(String rawUrl) {
    if (rawUrl == null || rawUrl.isBlank()) {
      return "";
    }
    String trimmed = rawUrl.trim();
    String lower = trimmed.toLowerCase(Locale.ROOT);
    if (lower.startsWith("https://") || lower.startsWith("http://")) {
      return trimmed;
    }
    return "";
  }

  record GroundedPriceCheckResult(
      String modelName,
      String summary,
      BigDecimal staticTotalGbp,
      BigDecimal liveTotalGbp,
      BigDecimal differenceGbp,
      List<MaterialPriceComparisonDto> items,
      List<PriceCitationDto> sources,
      List<String> searchQueries) {}
}
