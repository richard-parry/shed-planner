package com.shedplanner.planner.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.BuildScheduleSessionDto;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.dto.WeekendScheduleRequest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Prompt builder, schema, and parser for the Personalized Weekend Build Schedule. */
final class WeekendSchedulePromptSupport {

  static final String OPERATION_NAME = "Personalized Weekend Build Schedule";
  private static final int MIN_BUILDERS = 1;
  private static final int MAX_BUILDERS = 4;
  private static final int DEFAULT_HOURS = 6;
  private static final int MIN_HOURS = 3;
  private static final int MAX_HOURS = 10;
  private static final String TYPE_KEY = "type";
  private static final String TYPE_STRING = "string";
  private static final String TYPE_INTEGER = "integer";
  private static final String TYPE_OBJECT = "object";
  private static final String TYPE_ARRAY = "array";
  private static final String PROPS_KEY = "properties";

  private WeekendSchedulePromptSupport() {}

  /**
   * Normalizes an incoming weekend schedule request into bounded, uppercase builder profile inputs.
   * Called before constructing the AI prompt and parsing the schedule response.
   *
   * <p>Internally returns default values ({@code INTERMEDIATE}, {@code 1} builder, {@code 6}
   * hours/day, {@code STANDARD_DIY_POWER_TOOLS}) when {@code request} is {@code null}; otherwise
   * trims and upper-cases string preferences via {@link #textOrDefault} and clamps builder count
   * ({@code 1..4}) and daily hours ({@code 3..10}) via {@link #clamp}.
   *
   * @param request optional client request specifying skill level, builder count, hours, and tools
   * @return normalized {@link NormalizedScheduleInputs} record ready for prompt generation
   */
  static NormalizedScheduleInputs normalize(WeekendScheduleRequest request) {
    if (request == null) {
      return new NormalizedScheduleInputs(
          "INTERMEDIATE", MIN_BUILDERS, DEFAULT_HOURS, "STANDARD_DIY_POWER_TOOLS");
    }
    return new NormalizedScheduleInputs(
        textOrDefault(request.skillLevel(), "INTERMEDIATE"),
        clamp(request.buildersCount(), MIN_BUILDERS, MAX_BUILDERS, MIN_BUILDERS),
        clamp(request.hoursPerWeekendDay(), MIN_HOURS, MAX_HOURS, DEFAULT_HOURS),
        textOrDefault(request.toolLevel(), "STANDARD_DIY_POWER_TOOLS"));
  }

  /**
   * Normalizes an optional text preference to trimmed uppercase, falling back to a default when
   * absent or blank. Used by {@link #normalize(WeekendScheduleRequest)}.
   *
   * <p>Internally checks {@code value == null || value.isBlank()}, returning {@code fallback} when
   * empty or {@code value.trim().toUpperCase(Locale.ROOT)} otherwise.
   *
   * @param value raw input string, possibly {@code null} or blank
   * @param fallback default value returned when {@code value} is {@code null} or blank
   * @return trimmed uppercase string or {@code fallback}
   */
  private static String textOrDefault(String value, String fallback) {
    return value == null || value.isBlank() ? fallback : value.trim().toUpperCase(Locale.ROOT);
  }

  /**
   * Clamps an optional integer value to an inclusive range, returning a fallback if {@code null}.
   * Used by {@link #normalize(WeekendScheduleRequest)} to bound builder counts and daily hours.
   *
   * <p>Internally returns {@code fallback} when {@code value} is {@code null}; otherwise applies
   * {@code Math.max(min, Math.min(max, value))}.
   *
   * @param value optional integer input
   * @param min minimum allowed inclusive value
   * @param max maximum allowed inclusive value
   * @param fallback default integer returned when {@code value} is {@code null}
   * @return bounded integer within {@code [min, max]} or {@code fallback}
   */
  private static int clamp(Integer value, int min, int max, int fallback) {
    return value == null ? fallback : Math.max(min, Math.min(max, value));
  }

  /**
   * Builds the system instruction prompt guiding the LLM to act as a UK DIY project manager and
   * return strict JSON matching the weekend schedule contract. Used when invoking AI providers for
   * weekend schedule generation.
   *
   * <p>Internally returns a fixed prompt string instructing the model to tailor sessions to skill,
   * helpers, hours, and tools, flag weather-sensitive stages and two-person lifts, and output raw
   * JSON without markdown code fences following the embedded example schema.
   *
   * @return system prompt string for the AI schedule request
   */
  static String buildSystemInstruction() {
    return "You are a practical UK DIY project manager. Build a realistic weekend-by-weekend "
        + "shed construction schedule tailored to the builder's skill, helper count, daily hours, "
        + "and tool setup. Clearly flag weather-sensitive work (concrete curing, getting watertight, "
        + "roof felt/EPDM, exterior finishes) and tasks requiring a two-person lift (raising framed "
        + "walls, roof trusses, wide doors/glazing). Return ONLY valid JSON with no markdown fences: "
        + "{\"estimatedWeekends\":2,\"totalEstimatedHours\":24,\"summary\":\"...\","
        + "\"preparationChecklist\":[\"...\"],"
        + "\"sessions\":[{\"weekendNumber\":1,\"dayLabel\":\"Weekend 1 - Saturday\","
        + "\"focusTitle\":\"...\",\"estimatedHours\":6,\"tasks\":[\"...\"],"
        + "\"weatherSensitive\":true,\"weatherNote\":\"...\","
        + "\"twoPersonLiftRequired\":false,\"safetyAndSkillNote\":\"...\"}]}.";
  }

  /**
   * Assembles the user prompt containing the project specifications, builder profile, ordered build
   * stages, and essential base/roof checklist warnings. Used as the prompt body sent to the AI
   * provider.
   *
   * <p>Internally derives {@link ShedParameters} from {@code project}, runs {@link
   * ShedPlanCalculator#calculate} and {@link DiyChecklistBuilder#build} to obtain base and roof
   * gotchas, and appends project name, dimensions/materials, normalized builder inputs, each {@link
   * BuildStage} order and title, and checklist highlights into a {@link StringBuilder}.
   *
   * @param project persisted shed project entity with parameters and build stages
   * @param inputs normalized builder skill, headcount, daily hours, and tool level
   * @return formatted multi-line user prompt for schedule generation
   */
  static String buildUserPrompt(ShedProject project, NormalizedScheduleInputs inputs) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    DiyChecklistDto checklist = DiyChecklistBuilder.build(params, calc, Set.of());

    StringBuilder sb = new StringBuilder(1024);
    sb.append("Project: ")
        .append(project.getName())
        .append('\n')
        .append(
            String.format(
                Locale.ROOT,
                "Size: %.2fm x %.2fm x %.2fm | Base: %s | Roof: %s (%s) | Cladding: %s | Door: %s%n",
                params.widthMeters(),
                params.lengthMeters(),
                params.heightMeters(),
                params.baseMaterial(),
                params.roofType(),
                params.roofingMaterial(),
                params.cladding(),
                params.doorType()))
        .append("Builder Profile: skill=")
        .append(inputs.skillLevel())
        .append(", builders=")
        .append(inputs.buildersCount())
        .append(", hoursPerWeekendDay=")
        .append(inputs.hoursPerWeekendDay())
        .append(", tools=")
        .append(inputs.toolLevel())
        .append("\n\nBuild Stages:\n");
    for (BuildStage stage : project.getStages()) {
      sb.append("- Stage ")
          .append(stage.getStageOrder())
          .append(": ")
          .append(stage.getTitle())
          .append('\n');
    }

    sb.append("\nEssential Checklist Highlights:\n");
    for (ChecklistItemDto item : checklist.baseGotchas()) {
      sb.append("- Base: ").append(item.title()).append('\n');
    }
    for (ChecklistItemDto item : checklist.roofGotchas()) {
      sb.append("- Roof: ").append(item.title()).append('\n');
    }
    return sb.toString();
  }

  /**
   * Constructs the structured JSON Schema map describing the expected weekend schedule payload for
   * AI providers that support response schemas. Used to enforce typed JSON output from Gemini or
   * compatible providers.
   *
   * <p>Internally builds ordered {@link LinkedHashMap} property definitions for each session object
   * ({@code weekendNumber}, {@code dayLabel}, {@code focusTitle}, {@code estimatedHours}, {@code
   * tasks}, {@code weatherSensitive}, {@code weatherNote}, {@code twoPersonLiftRequired}, {@code
   * safetyAndSkillNote}) and nests them under the root {@code sessions} array alongside top-level
   * summary and checklist fields.
   *
   * @return nested JSON Schema map representing the schedule response structure
   */
  static Map<String, Object> buildResponseSchema() {
    Map<String, Object> sessionProps = new LinkedHashMap<>();
    sessionProps.put("weekendNumber", Map.of(TYPE_KEY, TYPE_INTEGER));
    sessionProps.put("dayLabel", Map.of(TYPE_KEY, TYPE_STRING));
    sessionProps.put("focusTitle", Map.of(TYPE_KEY, TYPE_STRING));
    sessionProps.put("estimatedHours", Map.of(TYPE_KEY, TYPE_INTEGER));
    sessionProps.put("tasks", Map.of(TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_STRING)));
    sessionProps.put("weatherSensitive", Map.of(TYPE_KEY, "boolean"));
    sessionProps.put("weatherNote", Map.of(TYPE_KEY, TYPE_STRING));
    sessionProps.put("twoPersonLiftRequired", Map.of(TYPE_KEY, "boolean"));
    sessionProps.put("safetyAndSkillNote", Map.of(TYPE_KEY, TYPE_STRING));

    Map<String, Object> rootProps = new LinkedHashMap<>();
    rootProps.put("estimatedWeekends", Map.of(TYPE_KEY, TYPE_INTEGER));
    rootProps.put("totalEstimatedHours", Map.of(TYPE_KEY, TYPE_INTEGER));
    rootProps.put("summary", Map.of(TYPE_KEY, TYPE_STRING));
    rootProps.put(
        "preparationChecklist",
        Map.of(TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_STRING)));
    rootProps.put(
        "sessions",
        Map.of(
            TYPE_KEY, TYPE_ARRAY, "items", Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, sessionProps)));
    return Map.of(TYPE_KEY, TYPE_OBJECT, PROPS_KEY, rootProps);
  }

  /**
   * Parses the AI provider's JSON response into a validated {@link WeekendScheduleReportDto}
   * enriched with project, profile, and model metadata. Called after receiving and parsing the JSON
   * tree from the AI service.
   *
   * <p>Internally iterates the {@code sessions} array in {@code root}, clamping {@code
   * weekendNumber} and {@code estimatedHours} to at least {@code 1} (defaulting hours to {@code
   * inputs.hoursPerWeekendDay()}), accumulating total hours and max weekend index as fallbacks,
   * extracting string lists and boolean/text flags via {@link AiJsonParseSupport}, and assembling
   * the final {@link WeekendScheduleReportDto}.
   *
   * @param projectId unique identifier of the shed project
   * @param inputs normalized builder profile used to generate the schedule
   * @param providerName identifier of the AI provider that fulfilled the request
   * @param modelName model identifier used to generate the schedule
   * @param generatedAt timestamp when the schedule was generated
   * @param root parsed JSON root node returned by the AI provider
   * @return populated {@link WeekendScheduleReportDto} with sanitized sessions and totals
   */
  static WeekendScheduleReportDto parseReport(
      UUID projectId,
      NormalizedScheduleInputs inputs,
      String providerName,
      String modelName,
      Instant generatedAt,
      JsonNode root) {
    List<BuildScheduleSessionDto> sessions = new ArrayList<>();
    int computedHours = 0;
    int maxWeekend = 0;
    JsonNode arr = root.path("sessions");
    if (arr.isArray()) {
      for (JsonNode item : arr) {
        int weekend = Math.max(1, AiJsonParseSupport.intValue(item, "weekendNumber", 1));
        int estHours =
            Math.max(
                1,
                AiJsonParseSupport.intValue(item, "estimatedHours", inputs.hoursPerWeekendDay()));
        computedHours += estHours;
        maxWeekend = Math.max(maxWeekend, weekend);
        sessions.add(
            new BuildScheduleSessionDto(
                weekend,
                AiJsonParseSupport.text(item, "dayLabel", "Weekend " + weekend),
                AiJsonParseSupport.text(item, "focusTitle", "Build session"),
                estHours,
                AiJsonParseSupport.stringList(item, "tasks"),
                AiJsonParseSupport.boolValue(item, "weatherSensitive", false),
                AiJsonParseSupport.text(item, "weatherNote", ""),
                AiJsonParseSupport.boolValue(item, "twoPersonLiftRequired", false),
                AiJsonParseSupport.text(item, "safetyAndSkillNote", "")));
      }
    }
    int totalHours =
        Math.max(
            1,
            AiJsonParseSupport.intValue(root, "totalEstimatedHours", Math.max(1, computedHours)));
    int estimatedWeekends =
        Math.max(
            1, AiJsonParseSupport.intValue(root, "estimatedWeekends", Math.max(1, maxWeekend)));
    String summary =
        AiJsonParseSupport.text(
            root, "summary", "Weekend schedule tailored to your builder profile.");
    List<String> prep = AiJsonParseSupport.stringList(root, "preparationChecklist");

    return new WeekendScheduleReportDto(
        projectId,
        inputs.skillLevel(),
        inputs.buildersCount(),
        inputs.hoursPerWeekendDay(),
        inputs.toolLevel(),
        providerName,
        modelName,
        generatedAt,
        estimatedWeekends,
        totalHours,
        summary,
        prep,
        sessions);
  }

  record NormalizedScheduleInputs(
      String skillLevel, int buildersCount, int hoursPerWeekendDay, String toolLevel) {}
}
