package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Prompt builder, schema, and parser for the Catalog-Grounded Material Substitution Advisor. */
final class MaterialSubstitutionPromptSupport {

  static final String OPERATION_NAME = "Catalog-Grounded Material Substitution Advisor";
  static final String DEFAULT_GOAL = "BALANCED";
  private static final Set<String> ALLOWED_GOALS =
      Set.of("BALANCED", "LOWEST_COST", "DURABILITY", "LOW_MAINTENANCE");
  private static final int SCALE_CURRENCY = 2;
  private static final String TYPE_KEY = "type";
  private static final String TYPE_STRING = "string";
  private static final String TYPE_OBJECT = "object";
  private static final String TYPE_ARRAY = "array";
  private static final String PROPS_KEY = "properties";

  private MaterialSubstitutionPromptSupport() {}

  /**
   * Normalizes a user-supplied optimization goal into one of the supported advisor modes.
   *
   * <p>Trims and uppercases {@code rawGoal} using {@link Locale#ROOT} and checks membership in
   * {@code ALLOWED_GOALS} ({@code BALANCED}, {@code LOWEST_COST}, {@code DURABILITY}, {@code
   * LOW_MAINTENANCE}), returning {@link #DEFAULT_GOAL} when {@code rawGoal} is null, blank, or
   * unrecognized.
   *
   * @param rawGoal raw optimization goal parameter from the caller
   * @return validated uppercase optimization goal constant
   */
  static String normalizeGoal(String rawGoal) {
    if (rawGoal == null || rawGoal.isBlank()) {
      return DEFAULT_GOAL;
    }
    String normalized = rawGoal.trim().toUpperCase(Locale.ROOT);
    return ALLOWED_GOALS.contains(normalized) ? normalized : DEFAULT_GOAL;
  }

  /**
   * Builds the system instruction constraining the AI model to catalog-grounded JSON substitutions.
   *
   * <p>Instructs the model to act as a UK shed materials specialist, suggest 3 to 6 substitutions
   * strictly from the supplied Shed Planner catalog, compute GBP cost deltas (negative for savings,
   * positive for upgrades), and emit a raw JSON object matching the expected schema without
   * markdown fences.
   *
   * @return system instruction prompt string
   */
  static String buildSystemInstruction() {
    return "You are a UK shed materials specialist. Suggest practical material substitutions "
        + "ONLY from the supplied Shed Planner catalog list (never invent external brands or "
        + "unlisted catalog entries). Calculate approximate GBP cost deltas using the catalog "
        + "unit prices and the plan quantities (negative means saving, positive means upgrade). "
        + "Return ONLY a valid JSON object with no markdown fences: "
        + "{\"summary\":\"...\",\"estimatedNetDeltaGbp\":0.00,"
        + "\"options\":[{\"currentMaterial\":\"...\",\"suggestedCatalogMaterial\":\"...\","
        + "\"suggestedSupplier\":\"...\",\"focusTag\":\"CHEAPER|DURABLE|LOW_MAINTENANCE|BALANCED\","
        + "\"estimatedCostDeltaGbp\":0.00,\"pros\":\"...\",\"cons\":\"...\","
        + "\"suitabilityNote\":\"...\"}]}. Suggest 3 to 6 relevant options.";
  }

  /**
   * Builds the user prompt listing the project's current materials and available catalog items.
   *
   * <p>Formats the project name, normalized optimization goal, every {@link MaterialItem} on {@code
   * project} (name, quantity, unit, estimated GBP cost, supplier), and every {@link
   * CatalogMaterialDto} (display name, category, unit cost, unit, supplier) so the model can
   * compute grounded cost deltas.
   *
   * @param project shed project whose bill of materials is being reviewed
   * @param goal normalized optimization goal
   * @param catalogMaterials available catalog alternatives allowed in recommendations
   * @return formatted prompt containing plan materials and catalog reference data
   */
  static String buildUserPrompt(
      ShedProject project, String goal, List<CatalogMaterialDto> catalogMaterials) {
    StringBuilder sb = new StringBuilder(1536);
    sb.append("Project: ")
        .append(project.getName())
        .append("\nOptimization Goal: ")
        .append(goal)
        .append("\nCurrent Plan Materials:\n");
    for (MaterialItem item : project.getMaterials()) {
      sb.append("- ")
          .append(item.getName())
          .append(": ")
          .append(item.getQuantity())
          .append(' ')
          .append(item.getUnit())
          .append(" | Est £")
          .append(item.getEstimatedCost())
          .append(" | Supplier: ")
          .append(item.getSuggestedSupplier())
          .append('\n');
    }

    sb.append("\nAvailable Catalog Materials (suggest ONLY from this list):\n");
    for (CatalogMaterialDto mat : catalogMaterials) {
      sb.append("- ")
          .append(mat.displayName())
          .append(" [")
          .append(mat.category())
          .append("]: £")
          .append(mat.unitCost())
          .append(" per ")
          .append(mat.unit())
          .append(" | Supplier: ")
          .append(mat.supplierName())
          .append('\n');
    }
    return sb.toString();
  }

  /**
   * Constructs the JSON Schema map enforced on structured AI substitution responses.
   *
   * <p>Defines an object schema with {@code summary} (string), {@code estimatedNetDeltaGbp}
   * (number), and {@code options} (array of option objects specifying current material, suggested
   * catalog material, supplier, focus tag, estimated cost delta, pros, cons, and suitability note).
   *
   * @return nested map representing the JSON Schema for {@link AiTextProvider.AiTextRequest}
   */
  static Map<String, Object> buildResponseSchema() {
    Map<String, Object> optionProps = new LinkedHashMap<>();
    optionProps.put("currentMaterial", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("suggestedCatalogMaterial", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("suggestedSupplier", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("focusTag", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("estimatedCostDeltaGbp", Map.of(TYPE_KEY, "number"));
    optionProps.put("pros", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("cons", Map.of(TYPE_KEY, TYPE_STRING));
    optionProps.put("suitabilityNote", Map.of(TYPE_KEY, TYPE_STRING));

    Map<String, Object> rootProps = new LinkedHashMap<>();
    rootProps.put("summary", Map.of(TYPE_KEY, TYPE_STRING));
    rootProps.put("estimatedNetDeltaGbp", Map.of(TYPE_KEY, "number"));
    rootProps.put(
        "options",
        Map.of(
            TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, optionProps)));
    return Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, rootProps);
  }

  /**
   * Sums the estimated GBP costs across all non-null material line items.
   *
   * <p>Iterates {@code materials}, adds every non-null {@link MaterialItem} estimated cost, and
   * rounds the sum to 2 decimal places using {@link RoundingMode#HALF_UP}.
   *
   * @param materials list of material items in the shed project
   * @return total baseline material cost scaled to 2 decimal places
   */
  static BigDecimal calculateCurrentTotal(List<MaterialItem> materials) {
    BigDecimal total = BigDecimal.ZERO;
    for (MaterialItem item : materials) {
      if (item.getEstimatedCost() != null) {
        total = total.add(item.getEstimatedCost());
      }
    }
    return total.setScale(SCALE_CURRENCY, RoundingMode.HALF_UP);
  }

  /**
   * Parses the AI model's JSON response into a {@link MaterialSubstitutionReportDto}.
   *
   * <p>Extracts {@code summary} with a default fallback message, iterates the {@code options} array
   * via {@link AiJsonParseSupport} to construct {@link MaterialSubstitutionOptionDto} records while
   * accumulating {@code sumDelta}, resolves {@code estimatedNetDeltaGbp} (falling back to {@code
   * sumDelta} rounded to 2 decimal places), and packages metadata and totals into the report DTO.
   *
   * @param projectId unique identifier of the analyzed shed project
   * @param goal normalized optimization goal used for the run
   * @param providerName display name of the AI provider that generated the advice
   * @param modelName model identifier used for generation
   * @param generatedAt timestamp when the report was generated
   * @param currentTotal baseline total GBP cost of current plan materials
   * @param root parsed JSON root node returned by the AI provider
   * @return populated {@link MaterialSubstitutionReportDto}
   */
  static MaterialSubstitutionReportDto parseReport(
      UUID projectId,
      String goal,
      String providerName,
      String modelName,
      Instant generatedAt,
      BigDecimal currentTotal,
      JsonNode root) {
    String summary =
        AiJsonParseSupport.text(
            root,
            "summary",
            "Catalog substitution review complete. Compare the options below against your goals.");
    List<MaterialSubstitutionOptionDto> options = new ArrayList<>();
    BigDecimal sumDelta = BigDecimal.ZERO;
    JsonNode arr = root.path("options");
    if (arr.isArray()) {
      for (JsonNode item : arr) {
        BigDecimal delta =
            AiJsonParseSupport.decimalValue(
                item, "estimatedCostDeltaGbp", BigDecimal.ZERO.setScale(SCALE_CURRENCY));
        sumDelta = sumDelta.add(delta);
        options.add(
            new MaterialSubstitutionOptionDto(
                AiJsonParseSupport.text(item, "currentMaterial", "Current material"),
                AiJsonParseSupport.text(item, "suggestedCatalogMaterial", "Catalog alternative"),
                AiJsonParseSupport.text(item, "suggestedSupplier", "Catalog supplier"),
                AiJsonParseSupport.text(item, "focusTag", "BALANCED").toUpperCase(Locale.ROOT),
                delta,
                AiJsonParseSupport.text(item, "pros", ""),
                AiJsonParseSupport.text(item, "cons", ""),
                AiJsonParseSupport.text(item, "suitabilityNote", "")));
      }
    }
    BigDecimal netDelta =
        AiJsonParseSupport.decimalValue(
            root, "estimatedNetDeltaGbp", sumDelta.setScale(SCALE_CURRENCY, RoundingMode.HALF_UP));
    return new MaterialSubstitutionReportDto(
        projectId,
        goal,
        providerName,
        modelName,
        generatedAt,
        summary,
        currentTotal,
        netDelta,
        options);
  }
}
