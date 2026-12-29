package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.LI_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.P_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SPAN_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.UL_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;

import com.shedplanner.jsf.dto.BuildScheduleSessionDto;
import com.shedplanner.jsf.dto.DesignAuditFindingDto;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import java.math.BigDecimal;
import java.util.List;

/** Renders AI advisory report sections (audit, explainer, schedule) for PDF export. */
@SuppressWarnings("PMD.TooManyMethods")
final class PdfAiReportSectionsRenderer {

  private static final String AI_TEXT_CLASS = "ai-text";
  private static final String METRIC_CELL_OPEN = "<td class=\"metric-cell\">";
  private static final String METRIC_LABEL_OPEN = "<span class=\"metric-label\">";
  private static final String METRIC_VALUE_OPEN = "<span class=\"metric-value\">";
  private static final String METRICS_TABLE_OPEN = "<table class=\"metrics-table\">";
  private static final String METRIC_CELL_4_OPEN = "<td class=\"metric-cell metric-cell-4\">";

  private PdfAiReportSectionsRenderer() {}

  static void appendDesignAudit(StringBuilder html, DesignAuditReportDto audit) {
    if (audit == null) {
      return;
    }
    appendSectionStart(html, "AI Design &amp; Cost-Optimization Audit");
    html.append(METRICS_TABLE_OPEN).append(TR_OPEN);
    appendMetric(html, METRIC_CELL_OPEN, "Verdict", safeText(audit.overallVerdict()));
    appendMetric(
        html,
        METRIC_CELL_OPEN,
        "Est. Potential Savings",
        formatGbp(audit.estimatedPotentialSavingsGbp()));
    appendMetric(
        html,
        METRIC_CELL_OPEN,
        "Provider &amp; Model",
        formatProviderModel(audit.providerName(), audit.modelName()));
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendSummary(html, audit.executiveSummary());
    for (DesignAuditFindingDto finding : audit.findings()) {
      appendAuditFinding(html, finding);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendAuditFinding(StringBuilder html, DesignAuditFindingDto finding) {
    String severity = AiProviderUiSupport.toAsciiUpper(finding.severity());
    String badgeClass =
        "HIGH".equals(severity)
            ? "status-fail"
            : "LOW".equals(severity) ? "status-pass" : "status-advisory";
    html.append("<div class=\"ai-card\"><div class=\"ai-card-head\"><strong>")
        .append(escapeXml(finding.title()))
        .append("</strong> <span class=\"ai-pill\">")
        .append(escapeXml(finding.category()))
        .append("</span> <span class=\"status-badge ")
        .append(badgeClass)
        .append("\">")
        .append(escapeXml(severity))
        .append(SPAN_CLOSE)
        .append(DIV_CLOSE);
    appendLabeledParagraph(html, null, finding.rationale(), AI_TEXT_CLASS);
    appendLabeledParagraph(html, "Suggested change: ", finding.suggestedChange(), AI_TEXT_CLASS);
    appendLabeledParagraph(html, "Expected impact: ", finding.expectedImpact(), "ai-impact");
    html.append(DIV_CLOSE);
  }

  static void appendPlanningExplainer(StringBuilder html, PlanningExplainerReportDto explainer) {
    if (explainer == null) {
      return;
    }
    appendSectionStart(html, "Plain-English Planning &amp; Structural Explainer");
    html.append(METRICS_TABLE_OPEN).append(TR_OPEN);
    appendMetric(
        html,
        METRIC_CELL_OPEN,
        "Provider &amp; Model",
        formatProviderModel(explainer.providerName(), explainer.modelName()));
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendTextCard(html, "Planning Permission in Plain English", explainer.planningPlainEnglish());
    appendTextCard(html, "Structural Checks in Plain English", explainer.structuralPlainEnglish());
    appendBulletBox(html, "Key Action Points", explainer.keyActionPoints());
    if (isNotBlank(explainer.neighbourCourtesyNote())) {
      html.append(
              "<div class=\"neighbour-note-box\"><strong>Draft Neighbour Courtesy Note</strong>"
                  + "<pre class=\"neighbour-note-text\">")
          .append(escapeXml(explainer.neighbourCourtesyNote()))
          .append("</pre></div>");
    }
    if (isNotBlank(explainer.disclaimer())) {
      html.append("<p class=\"ai-disclaimer\">")
          .append(escapeXml(explainer.disclaimer()))
          .append(P_CLOSE);
    }
    html.append(SECTION_CLOSE);
  }

  static void appendWeekendSchedule(StringBuilder html, WeekendScheduleReportDto schedule) {
    if (schedule == null) {
      return;
    }
    appendSectionStart(html, "Personalized Weekend Build Schedule");
    html.append(METRICS_TABLE_OPEN).append(TR_OPEN);
    appendMetric(
        html,
        METRIC_CELL_4_OPEN,
        "Estimated Weekends",
        Integer.toString(schedule.estimatedWeekends()));
    appendMetric(
        html, METRIC_CELL_4_OPEN, "Total Build Hours", schedule.totalEstimatedHours() + " hrs");
    appendMetric(
        html,
        METRIC_CELL_4_OPEN,
        "Crew",
        schedule.buildersCount() + " builder(s) - " + safeText(schedule.skillLevel()));
    appendMetric(
        html,
        METRIC_CELL_4_OPEN,
        "Provider &amp; Model",
        formatProviderModel(schedule.providerName(), schedule.modelName()));
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendSummary(html, schedule.summary());
    appendBulletBox(html, "Before Weekend 1:", schedule.preparationChecklist());
    for (BuildScheduleSessionDto session : schedule.sessions()) {
      appendScheduleSession(html, session);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendScheduleSession(StringBuilder html, BuildScheduleSessionDto session) {
    html.append("<div class=\"ai-card\"><div class=\"ai-card-head\"><strong>")
        .append(escapeXml(session.dayLabel()))
        .append(" &#8212; ")
        .append(escapeXml(session.focusTitle()))
        .append("</strong> <span class=\"ai-pill\">")
        .append(session.estimatedHours())
        .append(" hrs</span>");
    if (session.weatherSensitive()) {
      html.append(" <span class=\"status-badge status-advisory\">WEATHER</span>");
    }
    if (session.twoPersonLiftRequired()) {
      html.append(" <span class=\"status-badge status-fail\">2-PERSON LIFT</span>");
    }
    html.append(DIV_CLOSE);
    appendSimpleList(html, session.tasks());
    appendLabeledParagraph(html, "Weather: ", session.weatherNote(), AI_TEXT_CLASS);
    appendLabeledParagraph(html, "Tip: ", session.safetyAndSkillNote(), AI_TEXT_CLASS);
    html.append(DIV_CLOSE);
  }

  static void appendMetric(StringBuilder html, String cellOpen, String label, String value) {
    html.append(cellOpen)
        .append(METRIC_LABEL_OPEN)
        .append(label)
        .append(SPAN_CLOSE)
        .append(METRIC_VALUE_OPEN)
        .append(escapeXml(value))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE);
  }

  static void appendSummary(StringBuilder html, String summary) {
    if (isNotBlank(summary)) {
      html.append("<p class=\"ai-summary\">").append(escapeXml(summary)).append(P_CLOSE);
    }
  }

  static String formatProviderModel(String providerName, String modelName) {
    String provider = isNotBlank(providerName) ? providerName.trim() : "AI";
    if (!isNotBlank(modelName)) {
      return provider;
    }
    return provider + " (" + modelName.trim() + ")";
  }

  static String formatGbp(BigDecimal value) {
    if (value == null) {
      return "£0.00";
    }
    return "£" + value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
  }

  static boolean isNotBlank(String value) {
    return value != null && !value.isBlank();
  }

  private static String safeText(String value) {
    return value == null ? "" : value;
  }

  private static void appendTextCard(StringBuilder html, String title, String content) {
    if (!isNotBlank(content)) {
      return;
    }
    html.append("<div class=\"ai-card\"><strong>")
        .append(title)
        .append("</strong><p class=\"ai-text\">")
        .append(escapeXml(content))
        .append(P_CLOSE)
        .append(DIV_CLOSE);
  }

  private static void appendLabeledParagraph(
      StringBuilder html, String label, String text, String cssClass) {
    if (!isNotBlank(text)) {
      return;
    }
    html.append("<p class=\"").append(cssClass).append("\">");
    if (label != null) {
      html.append("<strong>").append(label).append("</strong>");
    }
    html.append(escapeXml(text)).append(P_CLOSE);
  }

  private static void appendBulletBox(StringBuilder html, String title, List<String> items) {
    if (items == null || items.isEmpty()) {
      return;
    }
    html.append("<div class=\"ai-prep-box\"><strong>").append(title).append("</strong>");
    appendSimpleList(html, items);
    html.append(DIV_CLOSE);
  }

  private static void appendSimpleList(StringBuilder html, List<String> items) {
    if (items == null || items.isEmpty()) {
      return;
    }
    html.append("<ul class=\"notes-list\">");
    for (String item : items) {
      html.append("<li>").append(escapeXml(item)).append(LI_CLOSE);
    }
    html.append(UL_CLOSE);
  }
}
