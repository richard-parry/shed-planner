package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

/** Builds side-by-side comparison cards and duplicate names for saved shed projects. */
public final class ProjectComparisonSupport {

  private static final int MAX_PROJECT_NAME_LENGTH = 120;
  private static final String COPY_SUFFIX = " (Copy)";
  private static final String NOT_SPECIFIED = "—";

  private ProjectComparisonSupport() {}

  /**
   * Builds immutable comparison view models for a list of saved shed projects. Used by the project
   * comparison page to display specs, costs, and planning/structural summaries side by side.
   *
   * <p>Returns an empty list when {@code details} is null or empty. Otherwise computes each
   * project's total estimated cost rounded to 2 decimal places ({@code RoundingMode.HALF_UP}),
   * tracks the minimum cost across the list, and converts each {@code ProjectDetailDto} via {@link
   * #toComparedProject(ProjectDetailDto, BigDecimal, boolean)}, flagging {@code lowestCost} only
   * when comparing multiple projects.
   *
   * @param details list of full project detail DTOs to compare
   * @return unmodifiable list of {@link ComparedProject} records in input order
   */
  static List<ComparedProject> buildComparison(List<ProjectDetailDto> details) {
    if (details == null || details.isEmpty()) {
      return List.of();
    }
    List<BigDecimal> costs = new ArrayList<>(details.size());
    BigDecimal minCost = null;
    for (ProjectDetailDto detail : details) {
      BigDecimal cost =
          PlanInstructionParser.totalEstimatedCost(detail).setScale(2, RoundingMode.HALF_UP);
      costs.add(cost);
      if (minCost == null || cost.compareTo(minCost) < 0) {
        minCost = cost;
      }
    }
    List<ComparedProject> result = new ArrayList<>(details.size());
    boolean multiple = details.size() > 1;
    for (int i = 0; i < details.size(); i++) {
      BigDecimal cost = costs.get(i);
      result.add(toComparedProject(details.get(i), cost, multiple && cost.compareTo(minCost) == 0));
    }
    return List.copyOf(result);
  }

  /**
   * Maps a single {@code ProjectDetailDto} and its rounded cost into a {@link ComparedProject}
   * display record. Used by {@link #buildComparison(List)} to normalize missing fields and status
   * badges uniformly across comparison columns.
   *
   * <p>Extracts dimensions, roof type, base material, cladding, and roofing material via {@code
   * PlanSummaryFormatter} (substituting {@link #NOT_SPECIFIED} for blank values), formats the
   * footprint area and structural check summary, resolves UK planning pill labels/CSS classes when
   * enabled (or {@code "Not Checked"} / neutral badge otherwise), and prefixes the GBP currency
   * symbol to {@code cost}.
   *
   * @param detail project detail DTO to convert
   * @param cost precomputed total estimated cost scaled to 2 decimal places
   * @param lowest whether this project ties for the lowest cost among multiple compared projects
   * @return populated {@link ComparedProject} record
   */
  private static ComparedProject toComparedProject(
      ProjectDetailDto detail, BigDecimal cost, boolean lowest) {
    String dims = PlanSummaryFormatter.dimensionsSummary(detail);
    String roof = PlanSummaryFormatter.findParameterValue(detail, "roof_type");
    String base = PlanSummaryFormatter.findParameterValue(detail, "base_material");
    String cladding = PlanSummaryFormatter.findParameterValue(detail, "cladding");
    String roofing = PlanSummaryFormatter.findParameterValue(detail, "roofing_material");
    boolean planningEnabled =
        detail.ukPlanningAssessment() != null && detail.ukPlanningAssessment().enabled();
    String planningLabel =
        planningEnabled
            ? PlanSummaryFormatter.ukPlanningPillLabel(detail.ukPlanningAssessment())
            : "Not Checked";
    String planningCss =
        planningEnabled
            ? PlanSummaryFormatter.ukPlanningPillCssClass(detail.ukPlanningAssessment())
            : "status-badge status-neutral";
    return new ComparedProject(
        detail.id(),
        detail.name(),
        dims.isEmpty() ? NOT_SPECIFIED : dims,
        formatFootprintArea(detail),
        roof.isEmpty() ? NOT_SPECIFIED : roof,
        base.isEmpty() ? NOT_SPECIFIED : base,
        cladding.isEmpty() ? NOT_SPECIFIED : cladding,
        roofing.isEmpty() ? NOT_SPECIFIED : roofing,
        cost,
        "£" + cost.toPlainString(),
        planningLabel,
        planningCss,
        formatStructuralSummary(detail.structuralChecks()),
        lowest);
  }

  /**
   * Parses a comma-separated string of project UUIDs into an ordered, deduplicated list. Used to
   * decode comparison selection query parameters from the projects page.
   *
   * <p>Returns an empty list for null or blank input; otherwise splits on {@code ","}, parses each
   * token via {@link #parseUuidOrNull(String)}, inserts non-null UUIDs into a {@link LinkedHashSet}
   * to preserve order while removing duplicates, and returns an immutable copy.
   *
   * @param rawCsv comma-separated UUID string
   * @return unmodifiable list of valid, unique {@link UUID} values in encounter order
   */
  static List<UUID> parseSelectedIds(String rawCsv) {
    if (rawCsv == null || rawCsv.isBlank()) {
      return List.of();
    }
    Set<UUID> parsed = new LinkedHashSet<>();
    for (String part : rawCsv.split(",")) {
      UUID id = parseUuidOrNull(part);
      if (id != null) {
        parsed.add(id);
      }
    }
    return List.copyOf(parsed);
  }

  /**
   * Safely parses a single string token into a {@link UUID}, returning {@code null} on invalid
   * input. Used by {@link #parseSelectedIds(String)} to ignore empty or malformed entries.
   *
   * <p>Trims {@code raw}, returns {@code null} if empty, and invokes {@link
   * UUID#fromString(String)} inside a try-catch block for {@link IllegalArgumentException}.
   *
   * @param raw candidate UUID string token
   * @return parsed {@link UUID}, or {@code null} if empty or invalid
   */
  private static UUID parseUuidOrNull(String raw) {
    String trimmed = raw.trim();
    if (trimmed.isEmpty()) {
      return null;
    }
    try {
      return UUID.fromString(trimmed);
    } catch (IllegalArgumentException ex) {
      return null;
    }
  }

  /**
   * Generates a bounded project name for a duplicated project by appending {@code " (Copy)"}. Used
   * when cloning an existing project so the new name stays within backend length limits.
   *
   * <p>Defaults null or blank {@code originalName} to {@code "Shed Project"}, truncates the trimmed
   * base name to {@code MAX_PROJECT_NAME_LENGTH - COPY_SUFFIX.length()} (113 characters) if needed
   * while trimming trailing whitespace, and appends {@code " (Copy)"}.
   *
   * @param originalName existing project name to base the duplicate name on
   * @return valid duplicate project name ending with {@code " (Copy)"}
   */
  static String buildDuplicateName(String originalName) {
    String trimmed =
        originalName == null || originalName.isBlank() ? "Shed Project" : originalName.trim();
    int maxBaseLen = MAX_PROJECT_NAME_LENGTH - COPY_SUFFIX.length();
    if (trimmed.length() > maxBaseLen) {
      trimmed = trimmed.substring(0, maxBaseLen).trim();
    }
    return trimmed + COPY_SUFFIX;
  }

  /**
   * Formats the project's ground footprint area in square meters for the comparison table. Used to
   * give a quick size comparison even when dimensions or planning data vary.
   *
   * <p>First tries parsing {@code "width"} and {@code "length"} parameters via {@link
   * #parseDoubleOrNull(String)} and formats their product to one decimal place ({@code "%.1f m²"}).
   * If either dimension is missing, falls back to {@code
   * detail.ukPlanningAssessment().floorAreaM2()} when positive, or returns {@link #NOT_SPECIFIED}.
   *
   * @param detail project detail DTO containing parameters and optional planning data
   * @return formatted area string (for example {@code "12.0 m²"}) or {@code "—"} if unknown
   */
  private static String formatFootprintArea(ProjectDetailDto detail) {
    Double width = parseDoubleOrNull(PlanSummaryFormatter.findParameterValue(detail, "width"));
    Double length = parseDoubleOrNull(PlanSummaryFormatter.findParameterValue(detail, "length"));
    if (width != null && length != null) {
      return String.format(Locale.ROOT, "%.1f m²", width * length);
    }
    if (detail.ukPlanningAssessment() != null && detail.ukPlanningAssessment().floorAreaM2() > 0) {
      return String.format(Locale.ROOT, "%.1f m²", detail.ukPlanningAssessment().floorAreaM2());
    }
    return NOT_SPECIFIED;
  }

  /**
   * Parses a numeric string into a {@link Double}, returning {@code null} if empty or non-numeric.
   * Used by {@link #formatFootprintArea(ProjectDetailDto)} to read dimension parameters safely.
   *
   * <p>Returns {@code null} immediately when {@code raw} is empty; otherwise delegates to {@link
   * Double#parseDouble(String)} and catches {@link NumberFormatException}.
   *
   * @param raw string representation of a floating-point number
   * @return parsed {@link Double}, or {@code null} if empty or unparseable
   */
  private static Double parseDoubleOrNull(String raw) {
    if (raw.isEmpty()) {
      return null;
    }
    try {
      return Double.parseDouble(raw);
    } catch (NumberFormatException ex) {
      return null;
    }
  }

  /**
   * Summarizes the outcome of structural screening checks for a comparison card. Used to condense
   * per-member structural results into a single table cell.
   *
   * <p>Returns {@link #NOT_SPECIFIED} when {@code checks} is null or empty. Otherwise counts
   * entries with status {@code "ADVISORY"}, returning {@code "All <n> passed"} when zero advisories
   * exist or {@code "<count> advisory"} when one or more advisories are present.
   *
   * @param checks list of structural check DTOs for the project
   * @return concise structural check summary or {@code "—"} when none exist
   */
  private static String formatStructuralSummary(List<StructuralCheckDto> checks) {
    if (checks == null || checks.isEmpty()) {
      return NOT_SPECIFIED;
    }
    long advisoryCount = checks.stream().filter(c -> "ADVISORY".equals(c.status())).count();
    if (advisoryCount == 0) {
      return "All " + checks.size() + " passed";
    }
    return advisoryCount + " advisory";
  }

  public record ComparedProject(
      UUID id,
      String name,
      String dimensions,
      String footprintArea,
      String roofType,
      String baseType,
      String cladding,
      String roofing,
      BigDecimal estimatedCost,
      String formattedCost,
      String planningStatusLabel,
      String planningStatusCssClass,
      String structuralSummary,
      boolean lowestCost) {}
}
