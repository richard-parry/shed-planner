package com.shedplanner.jsf.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Shared XHTML escaping, SVG normalization, and markup constants for PDF rendering. */
final class PdfHtmlSupport {

  static final String SECTION_OPEN = "<section class=\"section\">";
  static final String SECTION_CLOSE = "</section>";
  static final String TD_CLOSE = "</td>";
  static final String TH_CLOSE = "</th>";
  static final String TR_OPEN = "<tr>";
  static final String TR_CLOSE = "</tr>";
  static final String DIV_CLOSE = "</div>";
  static final String TABLE_CLOSE = "</table>";
  static final String TBODY_OPEN = "<tbody>";
  static final String TBODY_CLOSE = "</tbody>";
  static final String THEAD_OPEN = "<thead>";
  static final String THEAD_CLOSE = "</thead>";
  static final String UL_CLOSE = "</ul>";
  static final String LI_CLOSE = "</li>";
  static final String P_CLOSE = "</p>";
  static final String SPAN_CLOSE = "</span>";

  private static final String SVG_XMLNS_ATTR = " xmlns='http://www.w3.org/2000/svg'";
  private static final String DEFAULT_SVG_WIDTH = "260";
  private static final String DEFAULT_SVG_HEIGHT = "120";
  private static final Pattern WIDTH_ATTR_PATTERN = Pattern.compile("\\bwidth\\s*=");
  private static final Pattern HEIGHT_ATTR_PATTERN = Pattern.compile("\\bheight\\s*=");
  private static final Pattern XMLNS_ATTR_PATTERN = Pattern.compile("\\bxmlns\\s*=");
  private static final Pattern VIEW_BOX_PATTERN =
      Pattern.compile(
          "\\bviewBox\\s*=\\s*['\"]\\s*[-+]?[\\d.]+\\s+[-+]?[\\d.]+\\s+([\\d.]+)\\s+([\\d.]+)\\s*['\"]");

  private PdfHtmlSupport() {}

  static String toPdfSvgDataUri(String svg) {
    if (!SvgDataUriHelper.isSvgContent(svg)) {
      return "";
    }
    String normalized = normalizeSvgRoot(svg.trim());
    String encoded =
        Base64.getEncoder().encodeToString(normalized.getBytes(StandardCharsets.UTF_8));
    return "data:image/svg+xml;base64," + encoded;
  }

  static String normalizeSvgRoot(String svg) {
    int tagEnd = svg.indexOf('>');
    if (tagEnd < 0 || !svg.startsWith("<svg")) {
      return svg;
    }
    boolean selfClosing = svg.charAt(tagEnd - 1) == '/';
    int attrEnd = selfClosing ? tagEnd - 1 : tagEnd;
    String attrs = svg.substring(4, attrEnd);

    StringBuilder extra = new StringBuilder();
    if (!XMLNS_ATTR_PATTERN.matcher(attrs).find()) {
      extra.append(SVG_XMLNS_ATTR);
    }
    appendMissingDimensions(extra, attrs);
    if (extra.isEmpty()) {
      return svg;
    }
    return new StringBuilder(svg.length() + extra.length())
        .append(svg, 0, attrEnd)
        .append(extra)
        .append(svg, attrEnd, svg.length())
        .toString();
  }

  static String escapeXml(String raw) {
    if (raw == null || raw.isEmpty()) {
      return "";
    }
    StringBuilder escaped = new StringBuilder(raw.length() + 16);
    for (int i = 0; i < raw.length(); i++) {
      appendEscapedChar(escaped, raw.charAt(i));
    }
    return escaped.toString();
  }

  static void appendSectionStart(StringBuilder html, String headingHtml) {
    html.append(SECTION_OPEN)
        .append("<h2 class=\"section-heading\">")
        .append(headingHtml)
        .append("</h2>");
  }

  static void appendTd(StringBuilder html, String text) {
    html.append("<td>").append(escapeXml(text)).append(TD_CLOSE);
  }

  static void appendHeaderRow(StringBuilder html, String... headers) {
    html.append(THEAD_OPEN).append(TR_OPEN);
    for (String header : headers) {
      html.append("<th>").append(header).append(TH_CLOSE);
    }
    html.append(TR_CLOSE).append(THEAD_CLOSE);
  }

  private static void appendMissingDimensions(StringBuilder extra, String attrs) {
    boolean hasWidth = WIDTH_ATTR_PATTERN.matcher(attrs).find();
    boolean hasHeight = HEIGHT_ATTR_PATTERN.matcher(attrs).find();
    if (hasWidth && hasHeight) {
      return;
    }
    Matcher viewBoxMatcher = VIEW_BOX_PATTERN.matcher(attrs);
    String width = viewBoxMatcher.find() ? viewBoxMatcher.group(1) : DEFAULT_SVG_WIDTH;
    String height = viewBoxMatcher.hasMatch() ? viewBoxMatcher.group(2) : DEFAULT_SVG_HEIGHT;
    if (!hasWidth) {
      extra.append(" width='").append(width).append('\'');
    }
    if (!hasHeight) {
      extra.append(" height='").append(height).append('\'');
    }
  }

  private static void appendEscapedChar(StringBuilder out, char ch) {
    switch (ch) {
      case '&' -> out.append("&amp;");
      case '<' -> out.append("&lt;");
      case '>' -> out.append("&gt;");
      case '"' -> out.append("&quot;");
      case '\'' -> out.append("&#39;");
      default -> out.append(ch);
    }
  }
}
