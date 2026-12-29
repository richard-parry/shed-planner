package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.web.StockCuttingBarSupport.BarSegmentView;
import com.shedplanner.jsf.web.StockCuttingBarSupport.CuttingBarView;
import com.shedplanner.jsf.web.StockCuttingBarSupport.CuttingMaterialGroupView;
import java.util.List;

/** Renders the Stock-Length Cutting &amp; Nesting Plan section for PDF export. */
final class PdfStockNestingRenderer {

  private static final String LEGEND_HTML =
      "<div class=\"stock-legend\">"
          + "<span class=\"stock-legend-item\"><span class=\"stock-swatch"
          + " swatch-primary\">&#160;</span>Primary Cut</span>"
          + "<span class=\"stock-legend-item\"><span class=\"stock-swatch"
          + " swatch-noggin\">&#160;</span>Offcut Noggin</span>"
          + "<span class=\"stock-legend-item\"><span class=\"stock-swatch"
          + " swatch-waste\">&#160;</span>Offcut / Waste</span>"
          + "</div>";

  private PdfStockNestingRenderer() {}

  /**
   * Appends the Stock-Length Cutting &amp; Nesting Plan section when cutting bars are present.
   *
   * <p>Returns immediately if {@code StockCuttingBarSupport.buildGroups(project)} is empty.
   *
   * @param html target XHTML buffer
   * @param project project detail DTO supplying stock cutting bars
   */
  static void appendStockCuttingBars(StringBuilder html, ProjectDetailDto project) {
    List<CuttingMaterialGroupView> groups = StockCuttingBarSupport.buildGroups(project);
    if (groups.isEmpty()) {
      return;
    }
    appendSectionStart(html, "Stock-Length Cutting &amp; Nesting Plan");
    html.append(LEGEND_HTML);
    for (CuttingMaterialGroupView group : groups) {
      appendGroup(html, group);
    }
    html.append(SECTION_CLOSE);
  }

  private static void appendGroup(StringBuilder html, CuttingMaterialGroupView group) {
    String barUnit = group.totalBars() == 1 ? " stock bar" : " stock bars";
    html.append(
            "<div class=\"stock-nesting-group\"><table class=\"stock-nesting-header\"><tr><td><strong>")
        .append(escapeXml(group.stage()))
        .append("</strong> &#8212; ")
        .append(escapeXml(group.material()))
        .append("</td><td class=\"stock-nesting-meta\">")
        .append(group.totalBars())
        .append(barUnit)
        .append(" &#183; ")
        .append(escapeXml(group.totalStockMetersLabel()))
        .append(" &#183; ")
        .append(escapeXml(group.averageWastePercentLabel()))
        .append("</td></tr></table>");
    for (CuttingBarView bar : group.bars()) {
      appendBar(html, bar);
    }
    html.append(DIV_CLOSE);
  }

  private static void appendBar(StringBuilder html, CuttingBarView bar) {
    html.append("<div class=\"stock-bar-row\"><div class=\"stock-bar-label\"><strong>")
        .append(bar.barCount())
        .append("&#215;</strong> ")
        .append(escapeXml(bar.stockLengthLabel()))
        .append("</div><table class=\"stock-bar-track\">")
        .append(TR_OPEN);
    for (BarSegmentView seg : bar.segments()) {
      String segClass = seg.offcutNoggin() ? "stock-bar-seg-noggin" : "stock-bar-seg-primary";
      String labelHtml = seg.showInlineLabel() ? escapeXml(seg.label()) : "&#160;";
      html.append("<td class=\"stock-bar-seg ")
          .append(segClass)
          .append("\" style=\"width: ")
          .append(seg.widthPercentCss())
          .append(";\">")
          .append(labelHtml)
          .append(TD_CLOSE);
    }
    if (bar.wasteMm() > 0) {
      String wasteLabel = bar.showWasteInlineLabel() ? bar.wasteMm() + "mm" : "&#160;";
      html.append("<td class=\"stock-bar-waste\" style=\"width: ")
          .append(bar.wasteWidthPercentCss())
          .append(";\">")
          .append(wasteLabel)
          .append(TD_CLOSE);
    }
    html.append(TR_CLOSE)
        .append(TABLE_CLOSE)
        .append("<div class=\"stock-bar-caption\">")
        .append(escapeXml(bar.cutsSummary()))
        .append("</div></div>");
  }
}
