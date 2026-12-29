package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.DesignAuditFindingDto;
import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.PlanningRuleCheckDto;
import com.shedplanner.planner.dto.StockCuttingBarDto;
import com.shedplanner.planner.dto.StructuralCheckDto;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Prompt builder, schema, and parser for the AI Design &amp; Cost-Optimization Audit. */
final class DesignAuditPromptSupport {

  static final String OPERATION_NAME = "AI Design & Cost-Optimization Audit";
  private static final String TYPE_KEY = "type";
  private static final String TYPE_STRING = "string";
  private static final String TYPE_OBJECT = "object";
  private static final String TYPE_ARRAY = "array";
  private static final String PROPS_KEY = "properties";

  private DesignAuditPromptSupport() {}

  /**
   * Returns the system instruction governing the AI Design &amp; Cost-Optimization Audit response.
   *
   * <p>Used when sending a shed audit request to Gemini so the model acts as a UK timber-building
   * engineer and cost estimator and emits strict JSON without markdown fences.
   *
   * <p>Internally, it returns a constant prompt specifying the permitted finding categories,
   * severity levels, required JSON structure, and target recommendation count (3 to 6 items).
   *
   * @return the fixed system instruction string for the design audit model call
   */
  static String buildSystemInstruction() {
    return "You are a senior UK timber-building engineer and DIY cost estimator. "
        + "Audit the shed plan strictly using the provided dimensions, materials, cut-list waste, "
        + "structural span checks, and UK GPDO Class E planning status. "
        + "Return ONLY a valid JSON object matching this shape with no markdown fences: "
        + "{\"overallVerdict\":\"...\",\"executiveSummary\":\"...\","
        + "\"estimatedPotentialSavingsGbp\":0.00,"
        + "\"findings\":[{\"category\":\"WASTE|COST|STRUCTURAL|PLANNING|USABILITY\","
        + "\"severity\":\"HIGH|MEDIUM|LOW\",\"title\":\"...\",\"rationale\":\"...\","
        + "\"suggestedChange\":\"...\",\"expectedImpact\":\"...\"}]}. "
        + "Give 3 to 6 concrete, realistic UK-metric recommendations.";
  }

  /**
   * Builds a grounded user prompt summarizing all computed engineering, cost, and planning inputs
   * for a shed project.
   *
   * <p>Called before invoking Gemini so the audit evaluates exact dimensions, waste metrics, span
   * checks, and GPDO Class E planning compliance rather than guessing missing values.
   *
   * <p>Internally, it converts {@code project} into {@link ShedParameters}, runs {@link
   * ShedPlanCalculator#calculate}, builds stock cutting bars, structural screening checks, and UK
   * planning assessments, formats core geometry/specification lines, and appends material, waste,
   * structural, and planning summaries.
   *
   * @param project the saved shed project to audit
   * @return the formatted multi-section user prompt text
   */
  static String buildUserPrompt(ShedProject project) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    List<StockCuttingBarDto> stockBars = StockCuttingBarBuilder.build(calc);
    List<StructuralCheckDto> structural = StructuralScreeningEvaluator.evaluate(params, calc);
    UkPlanningAssessmentDto planning =
        UkPlanningPermissionEvaluator.evaluate(params, calc, UkPlanningInputs.fromProject(project));

    StringBuilder sb = new StringBuilder(1024);
    sb.append("Project: ")
        .append(project.getName())
        .append('\n')
        .append(
            String.format(
                Locale.ROOT,
                "Dimensions: %.2fm W x %.2fm L x %.2fm H eaves (overall %.2fm, area %.2fm2)%n",
                params.widthMeters(),
                params.lengthMeters(),
                params.heightMeters(),
                planning.overallHeightMeters(),
                planning.floorAreaM2()))
        .append("Roof: ")
        .append(params.roofType())
        .append(" / ")
        .append(params.roofingMaterial())
        .append("\nBase: ")
        .append(params.baseMaterial())
        .append("\nCladding: ")
        .append(params.cladding())
        .append("\nStud spacing: ")
        .append(params.studSpacingMm())
        .append("mm\nFloor decking: ")
        .append(params.floorDecking())
        .append("\nDoor: ")
        .append(params.doorType())
        .append(" on ")
        .append(params.doorPlacement())
        .append("\nWindows included: ")
        .append(params.includeWindows())
        .append('\n');

    appendMaterialSummary(sb, project.getMaterials());
    appendWasteSummary(sb, stockBars);
    appendStructuralSummary(sb, structural);
    appendPlanningSummary(sb, planning);
    return sb.toString();
  }

  /**
   * Builds the JSON Schema map constraining the Gemini structured output for a design audit.
   *
   * <p>Passed in the {@code response_format} payload of the Gemini Interactions request to enforce
   * typed fields for the overall verdict, savings estimate, and findings array.
   *
   * <p>Internally, it constructs nested {@link LinkedHashMap} definitions for each finding's string
   * fields ({@code category}, {@code severity}, {@code title}, {@code rationale}, {@code
   * suggestedChange}, {@code expectedImpact}) and wraps them alongside root verdict, summary, and
   * numeric savings fields.
   *
   * @return an immutable JSON Schema representation as nested maps
   */
  static Map<String, Object> buildResponseSchema() {
    Map<String, Object> findingProps = new LinkedHashMap<>();
    findingProps.put("category", Map.of(TYPE_KEY, TYPE_STRING));
    findingProps.put("severity", Map.of(TYPE_KEY, TYPE_STRING));
    findingProps.put("title", Map.of(TYPE_KEY, TYPE_STRING));
    findingProps.put("rationale", Map.of(TYPE_KEY, TYPE_STRING));
    findingProps.put("suggestedChange", Map.of(TYPE_KEY, TYPE_STRING));
    findingProps.put("expectedImpact", Map.of(TYPE_KEY, TYPE_STRING));

    Map<String, Object> rootProps = new LinkedHashMap<>();
    rootProps.put("overallVerdict", Map.of(TYPE_KEY, TYPE_STRING));
    rootProps.put("executiveSummary", Map.of(TYPE_KEY, TYPE_STRING));
    rootProps.put("estimatedPotentialSavingsGbp", Map.of(TYPE_KEY, "number"));
    rootProps.put(
        "findings",
        Map.of(
            TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, findingProps)));
    return Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, rootProps);
  }

  /**
   * Converts a parsed Gemini JSON response into a {@link DesignAuditReportDto}.
   *
   * <p>Used after receiving and deserializing a structured design audit payload so missing or
   * non-standard fields fall back safely to UI-ready defaults.
   *
   * <p>Internally, it reads {@code overallVerdict}, {@code executiveSummary}, and {@code
   * estimatedPotentialSavingsGbp} via {@link AiJsonParseSupport} with fallback defaults, iterates
   * over the {@code findings} array to normalize categories/severities to uppercase, and returns
   * the assembled report DTO.
   *
   * @param projectId identifier of the audited shed project
   * @param providerName AI provider label recorded on the report
   * @param modelName Gemini model identifier used to generate the audit
   * @param generatedAt timestamp when the audit report was produced
   * @param root parsed JSON root node of the structured audit response
   * @return the populated {@link DesignAuditReportDto}
   */
  static DesignAuditReportDto parseReport(
      UUID projectId, String providerName, String modelName, Instant generatedAt, JsonNode root) {
    String verdict = AiJsonParseSupport.text(root, "overallVerdict", "OPTIMIZATION_OPPORTUNITIES");
    String summary =
        AiJsonParseSupport.text(
            root, "executiveSummary", "Audit complete. Review the recommendations below.");
    BigDecimal savings =
        AiJsonParseSupport.decimalValue(
            root, "estimatedPotentialSavingsGbp", BigDecimal.ZERO.setScale(2));

    List<DesignAuditFindingDto> findings = new ArrayList<>();
    JsonNode arr = root.path("findings");
    if (arr.isArray()) {
      for (JsonNode item : arr) {
        findings.add(
            new DesignAuditFindingDto(
                AiJsonParseSupport.text(item, "category", "COST").toUpperCase(Locale.ROOT),
                AiJsonParseSupport.text(item, "severity", "MEDIUM").toUpperCase(Locale.ROOT),
                AiJsonParseSupport.text(item, "title", "Design optimization"),
                AiJsonParseSupport.text(item, "rationale", ""),
                AiJsonParseSupport.text(item, "suggestedChange", ""),
                AiJsonParseSupport.text(item, "expectedImpact", "")));
      }
    }
    return new DesignAuditReportDto(
        projectId, providerName, modelName, generatedAt, verdict, summary, savings, findings);
  }

  /**
   * Appends an itemized bill-of-materials list and summed GBP cost to the audit prompt buffer.
   *
   * <p>Used by {@link #buildUserPrompt} to expose item quantities and costs so the model can spot
   * high-cost drivers and substitution savings.
   *
   * <p>Internally, it accumulates non-null {@code estimatedCost} values into a running {@link
   * BigDecimal} total, writes one bullet line per material, and appends the total estimated cost.
   *
   * @param sb target prompt buffer
   * @param materials project material items to summarize
   */
  private static void appendMaterialSummary(StringBuilder sb, List<MaterialItem> materials) {
    BigDecimal total = BigDecimal.ZERO;
    sb.append("\nEstimated Materials:\n");
    for (MaterialItem item : materials) {
      if (item.getEstimatedCost() != null) {
        total = total.add(item.getEstimatedCost());
      }
      sb.append("- ")
          .append(item.getName())
          .append(": ")
          .append(item.getQuantity())
          .append(' ')
          .append(item.getUnit())
          .append(" (£")
          .append(item.getEstimatedCost())
          .append(")\n");
    }
    sb.append("Total Estimated Cost: £").append(total).append('\n');
  }

  /**
   * Appends timber stock-cutting waste metrics to the audit prompt buffer.
   *
   * <p>Used by {@link #buildUserPrompt} so the AI can identify stages with excessive offcut waste
   * and suggest stock-length or layout optimizations.
   *
   * <p>Internally, it returns immediately if {@code bars} is empty; otherwise it writes a {@code
   * Timber Stock Cutting Waste:} section showing stage, material, bar count, stock length, waste in
   * millimetres, and waste percentage for each bar group.
   *
   * @param sb target prompt buffer
   * @param bars calculated stock-cutting bar summaries
   */
  private static void appendWasteSummary(StringBuilder sb, List<StockCuttingBarDto> bars) {
    if (bars.isEmpty()) {
      return;
    }
    sb.append("\nTimber Stock Cutting Waste:\n");
    for (StockCuttingBarDto bar : bars) {
      sb.append("- ")
          .append(bar.stage())
          .append(" | ")
          .append(bar.material())
          .append(": ")
          .append(bar.barCount())
          .append(" x ")
          .append(bar.stockLengthMm())
          .append("mm, waste ")
          .append(bar.wasteMm())
          .append("mm (")
          .append(bar.wastePercent())
          .append("%)\n");
    }
  }

  /**
   * Appends structural span-screening results to the audit prompt buffer.
   *
   * <p>Used by {@link #buildUserPrompt} so the model avoids unsafe cost cuts on over-utilized
   * members and flags any marginal or failing spans.
   *
   * <p>Internally, it exits early if {@code checks} is empty; otherwise it writes each member's
   * section size, spacing, pass/fail status, utilization percentage, and engineering notes.
   *
   * @param sb target prompt buffer
   * @param checks structural screening check results
   */
  private static void appendStructuralSummary(StringBuilder sb, List<StructuralCheckDto> checks) {
    if (checks.isEmpty()) {
      return;
    }
    sb.append("\nStructural Span Screening:\n");
    for (StructuralCheckDto sc : checks) {
      sb.append("- ")
          .append(sc.member())
          .append(" (")
          .append(sc.sectionSize())
          .append(" @ ")
          .append(sc.spacingMm())
          .append("mm): ")
          .append(sc.status())
          .append(", ")
          .append(sc.utilizationPercent())
          .append("% utilization — ")
          .append(sc.notes())
          .append('\n');
    }
  }

  /**
   * Appends UK GPDO Class E planning status and non-passing rule checks to the audit prompt.
   *
   * <p>Used by {@link #buildUserPrompt} so design recommendations respect height and footprint
   * constraints relevant to permitted development in England.
   *
   * <p>Internally, it writes the overall enabled flag, status, and headline, then iterates over
   * {@code planning.checks()} and appends only rules whose normalized status is not {@code "pass"}.
   *
   * @param sb target prompt buffer
   * @param planning evaluated UK planning permission assessment
   */
  private static void appendPlanningSummary(StringBuilder sb, UkPlanningAssessmentDto planning) {
    sb.append("\nUK Planning (Class E): enabled=")
        .append(planning.enabled())
        .append(", status=")
        .append(planning.status())
        .append(", headline=")
        .append(planning.headline())
        .append('\n');
    for (PlanningRuleCheckDto check : planning.checks()) {
      if (!"pass".equals(UkPlanningInputs.normalizeAsciiLower(check.status()))) {
        sb.append("- ")
            .append(check.ruleName())
            .append(" [")
            .append(check.status())
            .append("]: ")
            .append(check.assessment())
            .append('\n');
      }
    }
  }
}
