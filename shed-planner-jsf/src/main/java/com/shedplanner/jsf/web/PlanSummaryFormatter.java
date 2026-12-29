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

  /**
   * Formats a compact dimension summary string (width by length, with optional height) for the
   * project plan header.
   *
   * <p>Returns an empty string if {@code project} is {@code null} or if either {@code "width"} or
   * {@code "length"} is missing. Looks up {@code "width"}, {@code "length"}, and {@code "height"}
   * via {@code findParameterValue(ProjectDetailDto, String)} and appends {@code " × <height>m"}
   * only when height is present.
   *
   * @param project project detail DTO, or {@code null}
   * @return formatted dimension string in meters, or an empty string if incomplete
   */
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

  /**
   * Looks up a project parameter value by key using ASCII case-insensitive matching.
   *
   * <p>Returns an empty string when {@code project} or {@code key} is {@code null}. Normalizes the
   * trimmed target key via {@code toAsciiLower(String)} and scans {@code project.parameters()} for
   * the first matching non-null entry, returning its trimmed value or an empty string when {@code
   * null} or absent.
   *
   * @param project project detail DTO, or {@code null}
   * @param key parameter key to search for, or {@code null}
   * @return trimmed parameter value, or an empty string if not found
   */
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

  /**
   * Formats the project's total estimated material cost as a pound sterling string with two decimal
   * places.
   *
   * <p>Obtains the total via {@code PlanInstructionParser.totalEstimatedCost(ProjectDetailDto)},
   * rounds to scale 2 using {@code RoundingMode.HALF_UP}, and prepends {@code "£"}.
   *
   * @param project project detail DTO, or {@code null}
   * @return formatted GBP total such as {@code "£0.00"}
   */
  static String formatEstimatedCostGbp(ProjectDetailDto project) {
    BigDecimal scaled =
        PlanInstructionParser.totalEstimatedCost(project)
            .setScale(COST_SCALE, RoundingMode.HALF_UP);
    return "£" + scaled.toPlainString();
  }

  /**
   * Returns the short pill label representing the UK Permitted Development (Class E) status.
   *
   * <p>Returns an empty string if {@code assessment} is {@code null} or disabled; otherwise
   * switches on {@code assessment.status()} to map pass, advisory, and fail statuses to their
   * concise UI labels, defaulting {@code null} or unknown values to an empty string.
   *
   * @param assessment UK planning assessment DTO, or {@code null}
   * @return short status pill label, or an empty string when disabled or unrecognized
   */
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

  /**
   * Returns the CSS class string styling the UK planning status pill in the plan summary header.
   *
   * <p>Returns {@code "status-badge"} when {@code assessment} is {@code null}, disabled, or has a
   * {@code null} or unrecognized status; otherwise appends {@code status-pass}, {@code
   * status-advisory}, or {@code status-fail}.
   *
   * @param assessment UK planning assessment DTO, or {@code null}
   * @return CSS class list for the planning status pill
   */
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

  /**
   * Computes the overall indicator state for the Planning tab badge in the project plan view.
   *
   * <p>Returns {@code "disabled"} when {@code assessment} is {@code null} or disabled. Inspects
   * both {@code assessment.status()} and every {@code PlanningRuleCheckDto} in {@code
   * assessment.checks()} for fail or advisory states, giving {@code "fail"} precedence over {@code
   * "advisory"} and otherwise returning {@code "pass"}.
   *
   * @param assessment UK planning assessment DTO, or {@code null}
   * @return one of {@code "disabled"}, {@code "fail"}, {@code "advisory"}, or {@code "pass"}
   */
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

  /**
   * Converts ASCII uppercase letters in a string to lowercase without locale dependence.
   *
   * <p>Iterates through {@code value} and shifts characters in {@code 'A'..'Z'} by {@code
   * ASCII_CASE_OFFSET} into a {@code StringBuilder}, leaving all other characters unchanged.
   *
   * @param value non-null input string
   * @return ASCII-lowercased string
   */
  private static String toAsciiLower(String value) {
    StringBuilder sb = new StringBuilder(value.length());
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      sb.append(ch >= 'A' && ch <= 'Z' ? (char) (ch + ASCII_CASE_OFFSET) : ch);
    }
    return sb.toString();
  }
}
