package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfAiReportSectionsRenderer.appendMetric;
import static com.shedplanner.jsf.web.PdfAiReportSectionsRenderer.appendSummary;
import static com.shedplanner.jsf.web.PdfAiReportSectionsRenderer.formatGbp;
import static com.shedplanner.jsf.web.PdfAiReportSectionsRenderer.formatProviderModel;
import static com.shedplanner.jsf.web.PdfAiReportSectionsRenderer.isNotBlank;
import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SPAN_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TBODY_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendHeaderRow;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendTd;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;

import com.shedplanner.jsf.dto.CoachMessageDto;
import com.shedplanner.jsf.dto.MaterialPriceComparisonDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionOptionDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import java.math.BigDecimal;
import java.math.RoundingMode;

/** Renders live price check, material substitutions, and build coach sections for PDF export. */
final class PdfAiPricingAndCoachRenderer {

  private static final String METRICS_TABLE_OPEN = "<table class=\"metrics-table\">";
  private static final String METRIC_CELL_4_OPEN = "<td class=\"metric-cell metric-cell-4\">";

  private PdfAiPricingAndCoachRenderer() {}

  static void appendPriceCheck(StringBuilder html, ProjectPriceCheckDto priceCheck) {
    if (priceCheck == null) {
      return;
    }
    appendSectionStart(html, "Live UK Material Price Check");
    html.append(METRICS_TABLE_OPEN).append(TR_OPEN);
    appendMetric(html, METRIC_CELL_4_OPEN, "Plan Estimate", formatGbp(priceCheck.staticTotalGbp()));
    appendMetric(
        html, METRIC_CELL_4_OPEN, "Live UK Estimate", formatGbp(priceCheck.liveTotalGbp()));
    appendSignedMetricCell(html, "Difference", priceCheck.differenceGbp());
    appendMetric(
        html,
        METRIC_CELL_4_OPEN,
        "Model &amp; Region",
        formatProviderModel(priceCheck.modelName(), priceCheck.region()));
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendSummary(html, priceCheck.summary());
    if (!priceCheck.items().isEmpty()) {
      html.append("<table class=\"detail-table\">");
      appendHeaderRow(
          html,
          "Material",
          "Qty",
          "Plan Est.",
          "Live Unit",
          "Live Total",
          "Diff",
          "Live Supplier &amp; Notes");
      html.append(TBODY_OPEN);
      for (MaterialPriceComparisonDto item : priceCheck.items()) {
        appendPriceRow(html, item);
      }
      html.append(TBODY_CLOSE).append(TABLE_CLOSE);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendPriceRow(StringBuilder html, MaterialPriceComparisonDto item) {
    html.append(TR_OPEN)
        .append("<td><strong>")
        .append(escapeXml(item.materialName()))
        .append("</strong>")
        .append(TD_CLOSE);
    appendTd(html, item.quantity() + " " + safeText(item.unit()));
    appendTd(html, formatGbp(item.staticEstimatedCost()));
    appendTd(html, formatGbp(item.liveUnitPrice()));
    appendTd(html, formatGbp(item.liveTotalCost()));
    html.append("<td><span class=\"")
        .append(diffCssClass(item.differenceGbp()))
        .append("\">")
        .append(escapeXml(formatSignedGbp(item.differenceGbp())))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE)
        .append("<td>")
        .append(escapeXml(item.liveSupplier()));
    if (isNotBlank(item.notes())) {
      html.append("<div class=\"price-item-note\">")
          .append(escapeXml(item.notes()))
          .append(DIV_CLOSE);
    }
    html.append(TD_CLOSE).append(TR_CLOSE);
  }

  static void appendSubstitutions(StringBuilder html, MaterialSubstitutionReportDto subs) {
    if (subs == null) {
      return;
    }
    appendSectionStart(html, "Catalog Material Substitution Advisor");
    html.append(METRICS_TABLE_OPEN).append(TR_OPEN);
    appendMetric(
        html, METRIC_CELL_4_OPEN, "Current Est. Total", formatGbp(subs.currentEstimatedTotalGbp()));
    appendSignedMetricCell(html, "Est. Net Cost Delta", subs.estimatedNetDeltaGbp());
    appendMetric(html, METRIC_CELL_4_OPEN, "Goal", safeText(subs.goal()));
    appendMetric(
        html,
        METRIC_CELL_4_OPEN,
        "Provider &amp; Model",
        formatProviderModel(subs.providerName(), subs.modelName()));
    html.append(TR_CLOSE).append(TABLE_CLOSE);
    appendSummary(html, subs.summary());
    if (!subs.options().isEmpty()) {
      html.append("<table class=\"detail-table\">");
      appendHeaderRow(
          html,
          "Current Material",
          "Catalog Alternative",
          "Focus",
          "Est. Delta",
          "Pros / Cons &amp; Fit");
      html.append(TBODY_OPEN);
      for (MaterialSubstitutionOptionDto opt : subs.options()) {
        appendSubstitutionRow(html, opt);
      }
      html.append(TBODY_CLOSE).append(TABLE_CLOSE);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendSubstitutionRow(StringBuilder html, MaterialSubstitutionOptionDto opt) {
    html.append(TR_OPEN)
        .append("<td><strong>")
        .append(escapeXml(opt.currentMaterial()))
        .append("</strong>")
        .append(TD_CLOSE)
        .append("<td><strong>")
        .append(escapeXml(opt.suggestedCatalogMaterial()))
        .append("</strong>");
    if (isNotBlank(opt.suggestedSupplier())) {
      html.append("<div class=\"price-item-note\">Supplier: ")
          .append(escapeXml(opt.suggestedSupplier()))
          .append(DIV_CLOSE);
    }
    html.append(TD_CLOSE)
        .append("<td><span class=\"ai-pill\">")
        .append(escapeXml(opt.focusTag()))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE)
        .append("<td><span class=\"")
        .append(diffCssClass(opt.estimatedCostDeltaGbp()))
        .append("\">")
        .append(escapeXml(formatSignedGbp(opt.estimatedCostDeltaGbp())))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE)
        .append("<td>");
    if (isNotBlank(opt.pros())) {
      html.append("<div class=\"price-item-note\"><strong>Pros:</strong> ")
          .append(escapeXml(opt.pros()))
          .append(DIV_CLOSE);
    }
    if (isNotBlank(opt.cons())) {
      html.append("<div class=\"price-item-note\"><strong>Cons:</strong> ")
          .append(escapeXml(opt.cons()))
          .append(DIV_CLOSE);
    }
    if (isNotBlank(opt.suitabilityNote())) {
      html.append("<div class=\"price-item-note\">")
          .append(escapeXml(opt.suitabilityNote()))
          .append(DIV_CLOSE);
    }
    html.append(TD_CLOSE).append(TR_CLOSE);
  }

  static void appendBuildCoach(StringBuilder html, ProjectCoachConversationDto coach) {
    if (coach == null || coach.messages().isEmpty()) {
      return;
    }
    appendSectionStart(html, "AI Shed Build Coach");
    html.append("<p class=\"ai-summary\">Model: ")
        .append(escapeXml(safeText(coach.modelName())))
        .append(" | Messages: ")
        .append(coach.messages().size())
        .append("</p>");
    for (CoachMessageDto msg : coach.messages()) {
      boolean isUser = "USER".equals(AiProviderUiSupport.toAsciiUpper(msg.role()));
      html.append("<div class=\"coach-msg ")
          .append(isUser ? "coach-msg-user" : "coach-msg-assistant")
          .append("\"><span class=\"coach-msg-role\">")
          .append(isUser ? "You" : "Build Coach")
          .append("</span><div class=\"coach-msg-content\">")
          .append(escapeXml(msg.content()))
          .append(DIV_CLOSE)
          .append(DIV_CLOSE);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendSignedMetricCell(StringBuilder html, String label, BigDecimal value) {
    html.append(METRIC_CELL_4_OPEN)
        .append("<span class=\"metric-label\">")
        .append(label)
        .append("</span><span class=\"metric-value ")
        .append(diffCssClass(value))
        .append("\">")
        .append(escapeXml(formatSignedGbp(value)))
        .append(SPAN_CLOSE)
        .append(TD_CLOSE);
  }

  private static String formatSignedGbp(BigDecimal value) {
    if (value == null) {
      return "£0.00";
    }
    BigDecimal scaled = value.setScale(2, RoundingMode.HALF_UP);
    int cmp = scaled.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "+£" + scaled.toPlainString();
    }
    if (cmp < 0) {
      return "-£" + scaled.abs().toPlainString();
    }
    return "£0.00";
  }

  private static String diffCssClass(BigDecimal value) {
    if (value == null) {
      return "price-diff-even";
    }
    int cmp = value.compareTo(BigDecimal.ZERO);
    if (cmp > 0) {
      return "price-diff-up";
    }
    if (cmp < 0) {
      return "price-diff-down";
    }
    return "price-diff-even";
  }

  private static String safeText(String value) {
    return value == null ? "" : value;
  }
}
