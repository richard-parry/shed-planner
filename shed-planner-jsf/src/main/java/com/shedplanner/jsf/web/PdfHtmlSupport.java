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

  /**
   * Converts raw SVG markup into a Base64-encoded data URI suitable for embedding in PDF XHTML
   * {@code <img>} elements.
   *
   * <p>Validates the input via {@code SvgDataUriHelper.isSvgContent(String)}, returning an empty
   * string when invalid; otherwise trims the markup, normalizes the root {@code <svg>} attributes
   * via {@code normalizeSvgRoot(String)}, Base64-encodes the UTF-8 bytes, and prepends {@code
   * data:image/svg+xml;base64,}.
   *
   * @param svg raw SVG markup to encode
   * @return Base64 SVG data URI, or an empty string if the input is not valid SVG content
   */
  static String toPdfSvgDataUri(String svg) {
    if (!SvgDataUriHelper.isSvgContent(svg)) {
      return "";
    }
    String normalized = normalizeSvgRoot(svg.trim());
    String encoded =
        Base64.getEncoder().encodeToString(normalized.getBytes(StandardCharsets.UTF_8));
    return "data:image/svg+xml;base64," + encoded;
  }

  /**
   * Ensures a root {@code <svg>} tag declares an XML namespace and explicit dimensions for PDF
   * rendering.
   *
   * <p>Locates the closing {@code >} of the opening {@code <svg} tag (accounting for self-closing
   * {@code />} syntax), inserts {@code xmlns='http://www.w3.org/2000/svg'} when {@code xmlns=} is
   * absent, and delegates missing {@code width}/{@code height} attributes to {@code
   * appendMissingDimensions(StringBuilder, String)}. Returns {@code svg} unchanged if it does not
   * start with a valid {@code <svg} tag or already specifies all required attributes.
   *
   * @param svg trimmed SVG markup
   * @return normalized SVG markup with namespace and dimension attributes present
   */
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

  /**
   * Escapes XML/XHTML reserved characters in plain text before embedding it into PDF markup.
   *
   * <p>Returns an empty string for {@code null} or empty input; otherwise iterates over each
   * character and delegates escaping to {@code appendEscapedChar(StringBuilder, char)}.
   *
   * @param raw untrusted or plain text value to escape
   * @return XML-escaped string, or an empty string when {@code raw} is {@code null} or empty
   */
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

  /**
   * Appends the opening {@code <section>} container and {@code <h2>} heading for a PDF report
   * section.
   *
   * <p>Writes {@code SECTION_OPEN}, {@code <h2 class="section-heading">}, the caller-supplied
   * {@code headingHtml} verbatim without escaping, and {@code </h2>} into {@code html}.
   *
   * @param html target XHTML buffer
   * @param headingHtml pre-escaped or static HTML heading text
   */
  static void appendSectionStart(StringBuilder html, String headingHtml) {
    html.append(SECTION_OPEN)
        .append("<h2 class=\"section-heading\">")
        .append(headingHtml)
        .append("</h2>");
  }

  /**
   * Appends a {@code <td>} table cell containing XML-escaped text to the PDF XHTML buffer.
   *
   * <p>Wraps the output of {@code escapeXml(text)} in {@code <td>} and {@code </td>}.
   *
   * @param html target XHTML buffer
   * @param text plain cell text to escape and append
   */
  static void appendTd(StringBuilder html, String text) {
    html.append("<td>").append(escapeXml(text)).append(TD_CLOSE);
  }

  /**
   * Appends a {@code <thead><tr>...</tr></thead>} header row for a PDF report table.
   *
   * <p>Opens {@code <thead><tr>}, writes each header string verbatim inside {@code <th>...</th>},
   * and closes the row and table header elements.
   *
   * @param html target XHTML buffer
   * @param headers column header labels written verbatim inside {@code <th>} elements
   */
  static void appendHeaderRow(StringBuilder html, String... headers) {
    html.append(THEAD_OPEN).append(TR_OPEN);
    for (String header : headers) {
      html.append("<th>").append(header).append(TH_CLOSE);
    }
    html.append(TR_CLOSE).append(THEAD_CLOSE);
  }

  /**
   * Appends missing {@code width} and {@code height} attributes for an {@code <svg>} opening tag.
   *
   * <p>Returns immediately when both {@code width=} and {@code height=} are already present in
   * {@code attrs}. Otherwise extracts dimensions from {@code viewBox} via {@code VIEW_BOX_PATTERN},
   * falling back to default dimensions ({@code 260} by {@code 120}) when no {@code viewBox}
   * matches, and appends whichever attribute is missing.
   *
   * @param extra buffer collecting additional root attributes
   * @param attrs existing attribute substring from the {@code <svg>} opening tag
   */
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

  /**
   * Appends a single character to {@code out}, escaping XML-significant characters as entities.
   *
   * <p>Translates {@code &}, {@code <}, {@code >}, {@code "}, and {@code '} to {@code &amp;},
   * {@code &lt;}, {@code &gt;}, {@code &quot;}, and {@code &#39;} respectively; appends all other
   * characters unchanged.
   *
   * @param out target string builder
   * @param ch character to inspect and append
   */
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
