package com.shedplanner.jsf.web;

import static com.shedplanner.jsf.web.PdfHtmlSupport.DIV_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.SECTION_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TABLE_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TD_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_CLOSE;
import static com.shedplanner.jsf.web.PdfHtmlSupport.TR_OPEN;
import static com.shedplanner.jsf.web.PdfHtmlSupport.appendSectionStart;
import static com.shedplanner.jsf.web.PdfHtmlSupport.escapeXml;
import static com.shedplanner.jsf.web.PdfHtmlSupport.toPdfSvgDataUri;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.web.PdfVisualCollector.CollectedViews;
import com.shedplanner.jsf.web.PdfVisualCollector.RenderableView;
import java.util.List;

/** Renders elevation SVGs and concept visualization sections for PDF export. */
final class PdfVisualAndPlanningRenderer {

  private static final int SINGLE_VIEW_COUNT = 1;

  private PdfVisualAndPlanningRenderer() {}

  static void appendElevations(StringBuilder html, ProjectDetailDto project) {
    boolean hasFront = SvgDataUriHelper.isSvgContent(project.frontViewSvg());
    boolean hasSide = SvgDataUriHelper.isSvgContent(project.sideViewSvg());
    if (!hasFront && !hasSide) {
      return;
    }
    appendSectionStart(html, "Finished Shed Elevations");
    html.append("<table class=\"elevation-table\">").append(TR_OPEN);
    if (hasFront) {
      appendElevationCell(
          html, "Front View", project.frontViewSvg(), project.name() + " front view");
    }
    if (hasSide) {
      appendElevationCell(html, "Side View", project.sideViewSvg(), project.name() + " side view");
    }
    html.append(TR_CLOSE).append(TABLE_CLOSE).append(SECTION_CLOSE);
  }

  static void appendConceptVisual(StringBuilder html, ProjectVisualDto visual) {
    if (visual == null) {
      return;
    }
    CollectedViews collected = PdfVisualCollector.collect(visual);
    List<RenderableView> embeddable = collected.views();
    if (embeddable.isEmpty()) {
      if (collected.sawWebp()) {
        appendSectionStart(html, "Concept Visualization");
        html.append(
                "<p class=\"empty-state\">Concept visual (WebP format) cannot be embedded in PDF"
                    + " exports. View it on the project plan page.</p>")
            .append(SECTION_CLOSE);
      }
      return;
    }
    appendSectionStart(html, "Concept Visualization");
    if (embeddable.size() == SINGLE_VIEW_COUNT) {
      RenderableView single = embeddable.get(0);
      html.append(
              "<div class=\"concept-visual-card\"><img class=\"concept-visual-img\" src=\"data:")
          .append(single.mime())
          .append(";base64,")
          .append(single.base64())
          .append("\" alt=\"")
          .append(escapeXml(single.label()))
          .append("\"/>");
      appendVisualMeta(html, visual);
      html.append(DIV_CLOSE).append(SECTION_CLOSE);
      return;
    }
    html.append("<div class=\"concept-visual-card\"><table class=\"concept-visual-grid\">");
    for (int i = 0; i < embeddable.size(); i += 2) {
      html.append(TR_OPEN);
      appendGridCell(html, embeddable.get(i));
      if (i + 1 < embeddable.size()) {
        appendGridCell(html, embeddable.get(i + 1));
      } else {
        html.append("<td class=\"concept-visual-grid-cell\">").append(TD_CLOSE);
      }
      html.append(TR_CLOSE);
    }
    html.append(TABLE_CLOSE);
    appendVisualMeta(html, visual);
    html.append(DIV_CLOSE).append(SECTION_CLOSE);
  }

  private static void appendGridCell(StringBuilder html, RenderableView view) {
    html.append(
            "<td class=\"concept-visual-grid-cell\"><img class=\"concept-visual-grid-img\""
                + " src=\"data:")
        .append(view.mime())
        .append(";base64,")
        .append(view.base64())
        .append("\" alt=\"")
        .append(escapeXml(view.label()))
        .append("\"/><div class=\"concept-visual-caption\">")
        .append(escapeXml(view.label()))
        .append(DIV_CLOSE)
        .append(TD_CLOSE);
  }

  private static void appendVisualMeta(StringBuilder html, ProjectVisualDto visual) {
    html.append("<div class=\"concept-visual-meta\">Model: ")
        .append(escapeXml(visual.modelName()))
        .append(" | Aspect Ratio: ")
        .append(escapeXml(visual.aspectRatio()));
    if (visual.settingNote() != null && !visual.settingNote().isBlank()) {
      html.append(" | Setting: ").append(escapeXml(visual.settingNote()));
    }
    html.append(DIV_CLOSE);
  }

  private static void appendElevationCell(
      StringBuilder html, String label, String svg, String altText) {
    html.append("<td class=\"elevation-cell\"><span class=\"elevation-label\">")
        .append(escapeXml(label))
        .append("</span><img class=\"elevation-svg\" src=\"")
        .append(toPdfSvgDataUri(svg))
        .append("\" alt=\"")
        .append(escapeXml(altText))
        .append("\"/>")
        .append(TD_CLOSE);
  }
}
