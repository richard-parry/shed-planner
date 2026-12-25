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

  private static void appendMetricCell(StringBuilder html, String label, String valueHtml) {
    html.append("<td class=\"metric-cell\"><span class=\"metric-label\">")
        .append(escapeXml(label))
        .append("</span><span class=\"metric-value\">")
        .append(valueHtml)
        .append(SPAN_CLOSE)
        .append(TD_CLOSE);
  }

  private static String planningBannerClass(String status) {
    return switch (status) {
      case "LIKELY_PERMITTED_DEVELOPMENT" -> "planning-banner-pass";
      case "LIKELY_PERMITTED_WITH_CHECKS" -> "planning-banner-advisory";
      case "PLANNING_PERMISSION_LIKELY_REQUIRED" -> "planning-banner-fail";
      case null, default -> "planning-banner-neutral";
    };
  }

  private static String ruleStatusBadgeClass(String status) {
    return switch (status) {
      case "PASS" -> "status-pass";
      case "FAIL" -> "status-fail";
      case null, default -> "status-advisory";
    };
  }
}
