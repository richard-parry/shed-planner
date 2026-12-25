package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectParameterDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formatting helpers for the sticky project plan summary header and planning tab indicator. */
final class PlanSummaryFormatter {

  private static final int COST_SCALE = 2;
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';
  private static final String STATUS_PASS = "LIKELY_PERMITTED_DEVELOPMENT";
  private static final String STATUS_ADVISORY = "LIKELY_PERMITTED_WITH_CHECKS";
  private static final String STATUS_FAIL = "PLANNING_PERMISSION_LIKELY_REQUIRED";
  private static final String CHECK_FAIL = "FAIL";
  private static final String CHECK_ADVISORY = "ADVISORY";

  private PlanSummaryFormatter() {}

  static String dimensionsSummary(ProjectDetailDto project) {
    if (project == null) {
      return "";
    }
    String width = findParameterValue(project, "width");
    String length = findParameterValue(project, "length");
    if (width.isEmpty() || length.isEmpty()) {
      return "";
    }
    String height = findParameterValue(project, "height");
    if (height.isEmpty()) {
      return width + "m × " + length + "m";
    }
    return width + "m × " + length + "m × " + height + "m";
  }

  static String findParameterValue(ProjectDetailDto project, String key) {
    if (project == null || key == null) {
      return "";
    }
    String target = toAsciiLower(key.trim());
    for (ProjectParameterDto param : project.parameters()) {
      if (param != null && param.key() != null && target.equals(toAsciiLower(param.key().trim()))) {
        return param.value() == null ? "" : param.value().trim();
      }
    }
    return "";
  }

  static String formatEstimatedCostGbp(ProjectDetailDto project) {
    BigDecimal scaled =
        PlanInstructionParser.totalEstimatedCost(project)
            .setScale(COST_SCALE, RoundingMode.HALF_UP);
    return "£" + scaled.toPlainString();
  }

  static String ukPlanningPillLabel(UkPlanningAssessmentDto assessment) {
    if (assessment == null || !assessment.enabled()) {
      return "";
    }
    return switch (assessment.status()) {
      case STATUS_PASS -> "UK PD: Likely Permitted";
      case STATUS_ADVISORY -> "UK PD: Advisory Checks";
      case STATUS_FAIL -> "UK PD: Permission Needed";
      case null, default -> "";
    };
  }

  static String ukPlanningPillCssClass(UkPlanningAssessmentDto assessment) {
    if (assessment == null || !assessment.enabled()) {
      return "status-badge";
    }
    return switch (assessment.status()) {
      case STATUS_PASS -> "status-badge status-pass";
      case STATUS_ADVISORY -> "status-badge status-advisory";
      case STATUS_FAIL -> "status-badge status-fail";
      case null, default -> "status-badge";
    };
  }

  static String planningTabIndicatorState(UkPlanningAssessmentDto assessment) {
    if (assessment == null || !assessment.enabled()) {
      return "disabled";
    }
    boolean hasFail = STATUS_FAIL.equals(assessment.status());
    boolean hasAdvisory = STATUS_ADVISORY.equals(assessment.status());
    for (PlanningRuleCheckDto check : assessment.checks()) {
      if (CHECK_FAIL.equals(check.status())) {
        hasFail = true;
      } else if (CHECK_ADVISORY.equals(check.status())) {
        hasAdvisory = true;
      }
    }
    if (hasFail) {
      return "fail";
    }
    return hasAdvisory ? "advisory" : "pass";
  }

  private static String toAsciiLower(String value) {
    StringBuilder sb = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      sb.append(ch >= 'A' && ch <= 'Z' ? (char) (ch + ASCII_CASE_OFFSET) : ch);
    }
    return sb.toString();
  }
}
