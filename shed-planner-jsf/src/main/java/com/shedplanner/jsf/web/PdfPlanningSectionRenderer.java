package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.LI_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.P_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SPAN_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.UL_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendHeaderRow;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendTd;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;

import com.shedplanner.jsf.dto.PlanningRuleCheckDto;
import com.shedplanner.jsf.dto.StructuralCheckDto;
import com.shedplanner.jsf.dto.UkPlanningAssessmentDto;
import java.util.List;
import java.util.Locale;

/** Renders the UK planning permission (Class E) assessment section for PDF export. */
final class PdfPlanningSectionRenderer {

  private static final double CONTINUOUS_SPAN_EPSILON = 0.001;

  private PdfPlanningSectionRenderer() {}

  /**
   * Appends the UK Planning Permission (Class E) assessment section to the PDF HTML buffer.
   *
   * <p>Exits early if {@code assessment} is {@code null} or disabled. Otherwise opens the section,
   * renders a status-styled banner with XML-escaped headline and summary, outputs a three-cell
   * metrics table (overall height, eaves height, footprint area), delegates rule checks and
   * advisory notes to {@code appendPlanningChecks} and {@code appendAdvisoryNotes}, and closes the
   * section.
   *
   * @param html target XHTML buffer
   * @param assessment UK planning assessment DTO to render, or {@code null}
   */
  static void appendUkPlanningAssessment(StringBuilder html, UkPlanningAssessmentDto assessment) {
    if (assessment == null || !assessment.enabled()) {
      return;
    }
    appendSectionStart(html, "UK Planning Permission Assessment (Class E)");
    html.append("<div class=\"planning-banner ")
        .append(planningBannerClass(assessment.status()))
        .append("\"><strong>")
        .append(escapeXml(assessment.headline()))
        .append("</strong><p>")
        .append(escapeXml(assessment.summary()))
        .append(P_CLOSE)
        .append(DIV_CLOSE)
        .append("<table class=\"metrics-table\">")
        .append(TR_OPEN);
    appendMetricCell(html, "Overall Height", assessment.overallHeightMeters() + "m");
    appendMetricCell(html, "Eaves Height", assessment.eavesHeightMeters() + "m");
    appendMetricCell(html, "Footprint Area", assessment.floorAreaM2() + " m&#178;");
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendPlanningChecks(html, assessment.checks());
    appendAdvisoryNotes(html, assessment.advisoryNotes());
    html.append(SECTION_CLOSE);
  }

  /**
   * Appends the Structural Span Screening (BS 5268-7 / TRADA C24) table section to the PDF buffer.
   *
   * <p>Skips rendering when {@code checks} is {@code null} or empty. Otherwise writes an
   * eight-column table and formats each check row using root-locale two-decimal meter values
   * (rendering spans {@code <= 0.001} as {@code "Continuous"}), utilization percentage, a
   * CSS-classified status badge, and XML-escaped member details.
   *
   * @param html target XHTML buffer
   * @param checks structural check results to render, or {@code null}
   */
  static void appendStructuralChecks(StringBuilder html, List<StructuralCheckDto> checks) {
    if (checks == null || checks.isEmpty()) {
      return;
    }
    appendSectionStart(html, "Structural Span Screening (BS 5268-7 / TRADA C24)");
    html.append("<table class=\"detail-table\">");
    appendHeaderRow(
        html,
        "Member",
        "Section Size",
        "Centres",
        "Span / Height",
        "Max Span",
        "Util.",
        "Status",
        "Notes");
    html.append(TBODY_OPEN);
    for (StructuralCheckDto check : checks) {
      String spanLabel =
          check.spanMeters() <= CONTINUOUS_SPAN_EPSILON
              ? "Continuous"
              : String.format(Locale.ROOT, "%.2fm", check.spanMeters());
      String maxLabel = String.format(Locale.ROOT, "%.2fm", check.maxAllowableSpanMeters());
      html.append(TR_OPEN)
          .append("<td><strong>")
          .append(escapeXml(check.member()))
          .append("</strong>")
          .append(TD_CLOSE);
      appendTd(html, check.sectionSize());
      appendTd(html, check.spacingMm() + "mm");
      appendTd(html, spanLabel);
      appendTd(html, maxLabel);
      appendTd(html, check.utilizationPercent() + "%");
      html.append("<td><span class=\"status-badge ")
          .append(ruleStatusBadgeClass(check.status()))
          .append("\">")
          .append(escapeXml(check.status()))
          .append(SPAN_CLOSE)
          .append(TD_CLOSE);
      appendTd(html, check.notes());
      html.append(TR_CLOSE);
    }
    html.append(TBODY_CLOSE).append(TABLE_CLOSE).append(SECTION_CLOSE);
  }

  /**
   * Appends the table of individual UK Permitted Development rule checks inside the planning
   * section.
   *
   * <p>Does nothing when {@code checks} is empty; otherwise outputs a four-column table ({@code
   * Rule}, {@code Status}, {@code UK PD Requirement}, {@code Assessment}) with status badges styled
   * via {@code ruleStatusBadgeClass(String)} and XML-escaped cell contents.
   *
   * @param html target XHTML buffer
   * @param checks list of planning rule check rows
   */
  private static void appendPlanningChecks(StringBuilder html, List<PlanningRuleCheckDto> checks) {
    if (checks.isEmpty()) {
      return;
    }
    html.append("<table class=\"detail-table\">");
    appendHeaderRow(html, "Rule", "Status", "UK PD Requirement", "Assessment");
    html.append(TBODY_OPEN);
    for (PlanningRuleCheckDto check : checks) {
      html.append(TR_OPEN)
          .append("<td><strong>")
          .append(escapeXml(check.ruleName()))
          .append("</strong>")
          .append(TD_CLOSE)
          .append("<td><span class=\"status-badge ")
          .append(ruleStatusBadgeClass(check.status()))
          .append("\">")
          .append(escapeXml(check.status()))
          .append(SPAN_CLOSE)
          .append(TD_CLOSE)
          .append("<td>")
          .append(escapeXml(check.requirement()))
          .append(TD_CLOSE)
          .append("<td>")
          .append(escapeXml(check.assessment()))
          .append(TD_CLOSE)
          .append(TR_CLOSE);
    }
    html.append(TBODY_CLOSE).append(TABLE_CLOSE);
  }

  /**
   * Appends planning advisory notes as an unordered HTML list when notes are present.
   *
   * <p>Returns immediately if {@code notes} is empty; otherwise wraps each XML-escaped note inside
   * {@code <li>...</li>} within {@code <ul class="notes-list">}.
   *
   * @param html target XHTML buffer
   * @param notes advisory note strings to render
   */
  private static void appendAdvisoryNotes(StringBuilder html, List<String> notes) {
    if (notes.isEmpty()) {
      return;
    }
    html.append("<ul class=\"notes-list\">");
    for (String note : notes) {
      html.append("<li>").append(escapeXml(note)).append(LI_CLOSE);
    }
    html.append(UL_CLOSE);
  }

  /**
   * Appends a single metric cell displaying a label and preformatted value inside the planning
   * metrics table.
   *
   * <p>XML-escapes {@code label} inside {@code <span class="metric-label">} and writes {@code
   * valueHtml} directly inside {@code <span class="metric-value">} to preserve HTML entities such
   * as {@code m&#178;}.
   *
   * @param html target XHTML buffer
   * @param label plain metric label to escape
   * @param valueHtml pre-formatted metric value HTML
   */
  private static void appendMetricCell(StringBuilder html, String label, String valueHtml) {
    html.append("<td class=\"metric-cell\"><span class=\"metric-label\">")
        .append(escapeXml(label))
        .append("</span><span class=\"metric-value\">")
        .append(valueHtml)
        .append(SPAN_CLOSE)
        .append(TD_CLOSE);
  }

  /**
   * Maps a UK planning assessment status code to the CSS modifier class for the PDF summary banner.
   *
   * <p>Maps {@code LIKELY_PERMITTED_DEVELOPMENT}, {@code LIKELY_PERMITTED_WITH_CHECKS}, and {@code
   * PLANNING_PERMISSION_LIKELY_REQUIRED} to pass, advisory, and fail banner classes respectively,
   * defaulting {@code null} or unrecognized statuses to {@code "planning-banner-neutral"}.
   *
   * @param status overall planning assessment status code, or {@code null}
   * @return CSS modifier class name for the planning banner
   */
  private static String planningBannerClass(String status) {
    return switch (status) {
      case "LIKELY_PERMITTED_DEVELOPMENT" -> "planning-banner-pass";
      case "LIKELY_PERMITTED_WITH_CHECKS" -> "planning-banner-advisory";
      case "PLANNING_PERMISSION_LIKELY_REQUIRED" -> "planning-banner-fail";
      case null, default -> "planning-banner-neutral";
    };
  }

  /**
   * Maps a planning or structural rule status code to its PDF status badge CSS class.
   *
   * <p>Returns {@code "status-pass"} for {@code "PASS"}, {@code "status-fail"} for {@code "FAIL"},
   * and {@code "status-advisory"} for {@code null} or any other status value.
   *
   * @param status rule check status string, or {@code null}
   * @return CSS class name for the status badge
   */
  private static String ruleStatusBadgeClass(String status) {
    return switch (status) {
      case "PASS" -> "status-pass";
      case "FAIL" -> "status-fail";
      case null, default -> "status-advisory";
    };
  }
}
