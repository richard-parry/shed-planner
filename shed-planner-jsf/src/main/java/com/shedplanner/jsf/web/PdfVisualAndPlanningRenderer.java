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
import java.util.Base64;

/** Renders elevation SVGs and concept visualization sections for PDF export. */
final class PdfVisualAndPlanningRenderer {

  private static final String MIME_PNG = "image/png";
  private static final String MIME_JPEG = "image/jpeg";
  private static final String MIME_WEBP = "image/webp";
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';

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
    String mime = resolveVisualMime(visual);
    if (mime.isEmpty()) {
      return;
    }
    if (MIME_WEBP.equals(mime)) {
      appendWebpFallback(html);
      return;
    }
    String base64 = visual.imageBase64() == null ? "" : visual.imageBase64().trim();
    if (!isValidBase64(base64)) {
      return;
    }
    appendSectionStart(html, "Concept Visualization");
    html.append("<div class=\"concept-visual-card\"><img class=\"concept-visual-img\" src=\"data:")
        .append(mime)
        .append(";base64,")
        .append(base64)
        .append("\" alt=\"Shed concept visualization\"/><div class=\"concept-visual-meta\">Model: ")
        .append(escapeXml(visual.modelName()))
        .append(" | Aspect Ratio: ")
        .append(escapeXml(visual.aspectRatio()));
    if (visual.settingNote() != null && !visual.settingNote().isBlank()) {
      html.append(" | Setting: ").append(escapeXml(visual.settingNote()));
    }
    html.append(DIV_CLOSE).append(DIV_CLOSE).append(SECTION_CLOSE);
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

  private static void appendWebpFallback(StringBuilder html) {
    appendSectionStart(html, "Concept Visualization");
    html.append(
            "<p class=\"empty-state\">Concept visual (WebP format) cannot be embedded in PDF"
                + " exports. View it on the project plan page.</p>")
        .append(SECTION_CLOSE);
  }

  private static String resolveVisualMime(ProjectVisualDto visual) {
    if (visual == null || visual.mimeType() == null || visual.mimeType().isBlank()) {
      return "";
    }
    String trimmed = visual.mimeType().trim();
    if (equalsAsciiIgnoreCase(trimmed, MIME_PNG)) {
      return MIME_PNG;
    }
    if (equalsAsciiIgnoreCase(trimmed, MIME_JPEG)) {
      return MIME_JPEG;
    }
    if (equalsAsciiIgnoreCase(trimmed, MIME_WEBP)) {
      return MIME_WEBP;
    }
    return "";
  }

  private static boolean equalsAsciiIgnoreCase(String value, String lowerTarget) {
    if (value.length() != lowerTarget.length()) {
      return false;
    }
    for (int i = 0; i < value.length(); i++) {
      char ch = value.charAt(i);
      char lower = ch >= 'A' && ch <= 'Z' ? (char) (ch + ASCII_CASE_OFFSET) : ch;
      if (lower != lowerTarget.charAt(i)) {
        return false;
      }
    }
    return true;
  }

  private static boolean isValidBase64(String value) {
    if (value.isEmpty()) {
      return false;
    }
    try {
      return Base64.getDecoder().decode(value).length > 0;
    } catch (IllegalArgumentException ex) {
      return false;
    }
  }
}
