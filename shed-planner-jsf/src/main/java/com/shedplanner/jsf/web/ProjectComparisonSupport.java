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

  static String buildDuplicateName(String originalName) {
    String trimmed =
        originalName == null || originalName.isBlank() ? "Shed Project" : originalName.trim();
    int maxBaseLen = MAX_PROJECT_NAME_LENGTH - COPY_SUFFIX.length();
    if (trimmed.length() > maxBaseLen) {
      trimmed = trimmed.substring(0, maxBaseLen).trim();
    }
    return trimmed + COPY_SUFFIX;
  }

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
