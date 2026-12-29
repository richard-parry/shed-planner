package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.PlanningExplainerRequest;
import com.shedplanner.planner.dto.PlanningRuleCheckDto;
import com.shedplanner.planner.dto.StructuralCheckDto;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Prompt builder, schema, and parser for the Plain-English Planning &amp; Structural Explainer. */
final class PlanningExplainerPromptSupport {

  static final String OPERATION_NAME = "Plain-English Planning & Structural Explainer";
  private static final String DEFAULT_DISCLAIMER =
      "Informal guidance only — not legal planning advice or a certified structural engineering"
          + " calculation. Confirm with your local planning authority (LPA) or a qualified"
          + " structural engineer before building.";
  private static final String TYPE_KEY = "type";
  private static final String TYPE_STRING = "string";
  private static final String TYPE_OBJECT = "object";
  private static final String TYPE_ARRAY = "array";
  private static final String PROPS_KEY = "properties";

  private PlanningExplainerPromptSupport() {}

  /**
   * Builds the system instruction for the plain-English UK planning and structural explainer AI
   * request.
   *
   * <p>Instructs the model to translate GPDO Class E planning checks and BS 5268-7 / TRADA C24
   * structural screening into jargon-free homeowner guidance, avoid inventing measurements, draft a
   * neighbour courtesy note, and respond solely with raw JSON matching the expected fields.
   *
   * @return system prompt string sent to the AI text router
   */
  static String buildSystemInstruction() {
    return "You are a friendly UK residential planning and timber-framing communicator. "
        + "Translate the project's UK GPDO Class E planning check and BS 5268-7 / TRADA C24 "
        + "structural screening into clear, jargon-free English for a homeowner, list practical "
        + "next actions, and draft a polite, concise neighbour courtesy note summarizing dimensions "
        + "and height. Never fabricate measurements not in the prompt. Return ONLY valid JSON with "
        + "no markdown fences: {\"planningPlainEnglish\":\"...\","
        + "\"structuralPlainEnglish\":\"...\",\"keyActionPoints\":[\"...\"],"
        + "\"neighbourCourtesyNote\":\"...\",\"disclaimer\":\"...\"}.";
  }

  /**
   * Builds the user prompt summarizing the shed's geometry, UK planning assessment, structural
   * screening results, and optional neighbour courtesy note inputs.
   *
   * <p>Computes {@code ShedParameters} and {@code ShedCalculationResult} from {@code project},
   * evaluates {@code UkPlanningPermissionEvaluator} and {@code StructuralScreeningEvaluator},
   * defaults a blank {@code neighbourName} to {@code "Neighbour"}, and appends each planning rule
   * check and structural member span utilization into a structured prompt string.
   *
   * @param project the shed project being explained
   * @param request optional request parameters providing neighbour greeting name and planned start
   *     timing; may be {@code null}
   * @return formatted user prompt ready for the AI model
   */
  static String buildUserPrompt(ShedProject project, PlanningExplainerRequest request) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    UkPlanningAssessmentDto planning =
        UkPlanningPermissionEvaluator.evaluate(params, calc, UkPlanningInputs.fromProject(project));
    List<StructuralCheckDto> structural = StructuralScreeningEvaluator.evaluate(params, calc);
    String neighbour =
        request == null || request.neighbourName() == null || request.neighbourName().isBlank()
            ? "Neighbour"
            : request.neighbourName().trim();
    String startNote =
        request == null || request.plannedStartNote() == null
            ? ""
            : request.plannedStartNote().trim();

    StringBuilder sb = new StringBuilder(1024);
    sb.append("Project: ")
        .append(project.getName())
        .append('\n')
        .append(
            String.format(
                Locale.ROOT,
                "Dimensions: %.2fm W x %.2fm L | Eaves %.2fm | Overall Height %.2fm | Footprint %.2fm2%n",
                params.widthMeters(),
                params.lengthMeters(),
                planning.eavesHeightMeters(),
                planning.overallHeightMeters(),
                planning.floorAreaM2()))
        .append("Roof: ")
        .append(params.roofType())
        .append(" | Cladding: ")
        .append(params.cladding())
        .append("\nNeighbour greeting name: ")
        .append(neighbour);
    if (!startNote.isEmpty()) {
      sb.append("\nPlanned build start / timing: ").append(startNote);
    }

    sb.append("\n\nUK Planning Assessment:\n- Enabled: ")
        .append(planning.enabled())
        .append("\n- Status: ")
        .append(planning.status())
        .append("\n- Headline: ")
        .append(planning.headline())
        .append("\n- Summary: ")
        .append(planning.summary())
        .append('\n');
    for (PlanningRuleCheckDto check : planning.checks()) {
      sb.append("- ")
          .append(check.ruleName())
          .append(" [")
          .append(check.status())
          .append("]: ")
          .append(check.assessment())
          .append('\n');
    }

    sb.append("\nStructural Screening Checks:\n");
    for (StructuralCheckDto sc : structural) {
      sb.append("- ")
          .append(sc.member())
          .append(" (")
          .append(sc.sectionSize())
          .append(", ")
          .append(sc.spacingMm())
          .append("mm centres): span ")
          .append(sc.spanMeters())
          .append("m vs max ")
          .append(sc.maxAllowableSpanMeters())
          .append("m (")
          .append(sc.utilizationPercent())
          .append("%, ")
          .append(sc.status())
          .append(") — ")
          .append(sc.notes())
          .append('\n');
    }
    return sb.toString();
  }

  /**
   * Builds the JSON schema map constraining the AI provider's structured response for the planning
   * explainer report.
   *
   * <p>Defines an object schema containing string properties for {@code planningPlainEnglish},
   * {@code structuralPlainEnglish}, {@code neighbourCourtesyNote}, and {@code disclaimer}, plus a
   * string array property for {@code keyActionPoints}.
   *
   * @return schema definition map compatible with {@code AiTextRouterService}
   */
  static Map<String, Object> buildResponseSchema() {
    Map<String, Object> props = new LinkedHashMap<>();
    props.put("planningPlainEnglish", Map.of(TYPE_KEY, TYPE_STRING));
    props.put("structuralPlainEnglish", Map.of(TYPE_KEY, TYPE_STRING));
    props.put(
        "keyActionPoints", Map.of(TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_STRING)));
    props.put("neighbourCourtesyNote", Map.of(TYPE_KEY, TYPE_STRING));
    props.put("disclaimer", Map.of(TYPE_KEY, TYPE_STRING));
    return Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, props);
  }

  /**
   * Parses the AI model's JSON output into a {@code PlanningExplainerReportDto} with fallback
   * defaults for missing text fields.
   *
   * <p>Extracts text fields and the {@code keyActionPoints} list via {@code AiJsonParseSupport},
   * falling back to standard guidance strings for missing planning/structural summaries, an empty
   * string for {@code neighbourCourtesyNote}, and {@code DEFAULT_DISCLAIMER} when no disclaimer is
   * returned.
   *
   * @param projectId unique identifier of the shed project
   * @param providerName name of the AI provider that produced the response
   * @param modelName model identifier that produced the response
   * @param generatedAt timestamp when the report was generated
   * @param root parsed JSON root node returned by the AI provider
   * @return populated planning explainer report DTO
   */
  static PlanningExplainerReportDto parseReport(
      UUID projectId, String providerName, String modelName, Instant generatedAt, JsonNode root) {
    return new PlanningExplainerReportDto(
        projectId,
        providerName,
        modelName,
        generatedAt,
        AiJsonParseSupport.text(
            root,
            "planningPlainEnglish",
            "Review your UK Permitted Development checklist above to confirm compliance."),
        AiJsonParseSupport.text(
            root,
            "structuralPlainEnglish",
            "Review the structural span checks above for joist and rafter utilization."),
        AiJsonParseSupport.stringList(root, "keyActionPoints"),
        AiJsonParseSupport.text(root, "neighbourCourtesyNote", ""),
        AiJsonParseSupport.text(root, "disclaimer", DEFAULT_DISCLAIMER));
  }
}
