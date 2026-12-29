package com.shedplanner.planner.service;

/** Low-level blueprint SVG primitive helpers for truss and joint diagrams. */
final class SvgBlueprintPrimitives {

  static final String TIMBER_STROKE = "#8b5a2b";
  static final String GUSSET_FILL = "#d6a77a";
  static final String GUSSET_STROKE = "#4a2511";
  static final String INK_COLOR = "#1a202c";
  static final String ACCENT_BLUE = "#2b6cb0";
  static final String MUTED_COLOR = "#4a5568";
  static final String FONT_SMALL = "6.0";
  static final String FONT_MED = "6.2";
  static final String FONT_FOOTNOTE = "7.8";

  private SvgBlueprintPrimitives() {}

  /**
   * Appends a plywood gusset plate rectangle with five nail markers (four corners plus center).
   *
   * <p>Used by roof truss and joint blueprint diagram builders to render gusset connections.
   *
   * <p>Writes an SVG {@code <rect>} styled with {@link #GUSSET_FILL} and {@link #GUSSET_STROKE},
   * then calls {@link #appendNail(StringBuilder, int, int)} at inset corner offsets of 4 units and
   * at the box midpoint.
   *
   * @param svg target SVG {@link StringBuilder}
   * @param x top-left X coordinate in SVG units
   * @param y top-left Y coordinate in SVG units
   * @param w rectangle width in SVG units
   * @param h rectangle height in SVG units
   */
  static void appendGussetBox(StringBuilder svg, int x, int y, int w, int h) {
    svg.append("<rect x='")
        .append(x)
        .append("' y='")
        .append(y)
        .append("' width='")
        .append(w)
        .append("' height='")
        .append(h)
        .append("' rx='1' fill='")
        .append(GUSSET_FILL)
        .append("' stroke='")
        .append(GUSSET_STROKE)
        .append("' stroke-width='1'/>");
    appendNail(svg, x + 4, y + 4);
    appendNail(svg, x + w - 4, y + 4);
    appendNail(svg, x + 4, y + h - 4);
    appendNail(svg, x + w - 4, y + h - 4);
    appendNail(svg, x + w / 2, y + h / 2);
  }

  /**
   * Appends a small circular nail-head marker at the specified SVG coordinates.
   *
   * <p>Called by {@link #appendGussetBox(StringBuilder, int, int, int, int)} and joint diagram
   * renderers.
   *
   * <p>Emits an SVG {@code <circle>} with radius {@code 1.1} filled with {@link #INK_COLOR}.
   *
   * @param svg target SVG {@link StringBuilder}
   * @param cx circle center X coordinate
   * @param cy circle center Y coordinate
   */
  static void appendNail(StringBuilder svg, int cx, int cy) {
    svg.append("<circle cx='")
        .append(cx)
        .append("' cy='")
        .append(cy)
        .append("' r='1.1' fill='")
        .append(INK_COLOR)
        .append("'/>");
  }

  /**
   * Appends a straight SVG {@code <line>} primitive with explicit stroke colour and width.
   *
   * <p>Used across blueprint builders for timber outlines, pitch lines, and reference guides.
   *
   * <p>Serializes {@code x1}, {@code y1}, {@code x2}, {@code y2}, {@code stroke}, and {@code
   * stroke-width} attributes directly into {@code svg}.
   *
   * @param svg target SVG {@link StringBuilder}
   * @param x1 start X coordinate
   * @param y1 start Y coordinate
   * @param x2 end X coordinate
   * @param y2 end Y coordinate
   * @param stroke SVG stroke colour string
   * @param width SVG stroke-width value
   */
  static void appendLine(
      StringBuilder svg, int x1, int y1, int x2, int y2, String stroke, String width) {
    svg.append("<line x1='")
        .append(x1)
        .append("' y1='")
        .append(y1)
        .append("' x2='")
        .append(x2)
        .append("' y2='")
        .append(y2)
        .append("' stroke='")
        .append(stroke)
        .append("' stroke-width='")
        .append(width)
        .append("'/>");
  }

  /**
   * Appends a horizontal dimension line with end ticks and a centered text label.
   *
   * <p>Used to annotate horizontal spans and offsets on SVG structural blueprints.
   *
   * <p>Draws a single SVG {@code <path>} containing vertical tick marks at {@code x1} and {@code
   * x2} (from {@code y - 3} to {@code y + 3}) connected by a horizontal line at {@code y}, followed
   * by {@link #centeredText(int, int, String, String, String)} at {@code ((x1 + x2) / 2, y +
   * offset)}.
   *
   * @param svg target SVG {@link StringBuilder}
   * @param x1 left endpoint X coordinate
   * @param x2 right endpoint X coordinate
   * @param y baseline Y coordinate of the dimension line
   * @param offset vertical text offset relative to {@code y}
   * @param label dimension text to display (escaped for SVG)
   */
  static void appendDimH(StringBuilder svg, int x1, int x2, int y, int offset, String label) {
    svg.append("<path d='M")
        .append(x1)
        .append(' ')
        .append(y - 3)
        .append("v6M")
        .append(x2)
        .append(' ')
        .append(y - 3)
        .append("v6M")
        .append(x1)
        .append(' ')
        .append(y)
        .append('H')
        .append(x2)
        .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/>")
        .append(centeredText((x1 + x2) / 2, y + offset, "6.5", "#2d3748", label));
  }

  /**
   * Appends a vertical dimension line with end ticks and a -90-degree rotated text label.
   *
   * <p>Used to annotate vertical heights and rises on SVG structural blueprints.
   *
   * <p>Draws an SVG {@code <path>} with horizontal ticks at {@code y1} and {@code y2} connected
   * along {@code x}, followed by a {@code <text>} element centered at {@code (x + offset, (y1 + y2)
   * / 2)} rotated {@code -90} degrees and escaped via {@link
   * UnitFormatSupport#escapeSvgText(String)}.
   *
   * @param svg target SVG {@link StringBuilder}
   * @param x baseline X coordinate of the dimension line
   * @param y1 top endpoint Y coordinate
   * @param y2 bottom endpoint Y coordinate
   * @param offset horizontal text offset relative to {@code x}
   * @param label dimension text to display (escaped for SVG)
   */
  static void appendDimV(StringBuilder svg, int x, int y1, int y2, int offset, String label) {
    int tx = x + offset;
    int my = (y1 + y2) / 2;
    svg.append("<path d='M")
        .append(x - 3)
        .append(' ')
        .append(y1)
        .append("h6M")
        .append(x - 3)
        .append(' ')
        .append(y2)
        .append("h6M")
        .append(x)
        .append(' ')
        .append(y1)
        .append('V')
        .append(y2)
        .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/><text x='")
        .append(tx)
        .append("' y='")
        .append(my)
        .append("' text-anchor='middle' font-size='6.4' fill='#2d3748' transform='rotate(-90 ")
        .append(tx)
        .append(' ')
        .append(my)
        .append(")'>")
        .append(UnitFormatSupport.escapeSvgText(label))
        .append("</text>");
  }

  /**
   * Builds a horizontally centered SVG {@code <text>} element string.
   *
   * <p>Used by dimension helpers and diagram renderers for labels and annotations.
   *
   * <p>Formats an SVG {@code <text>} node with {@code text-anchor='middle'} and escapes {@code
   * text} through {@link UnitFormatSupport#escapeSvgText(String)}.
   *
   * @param x center X coordinate
   * @param y text baseline Y coordinate
   * @param size font size string
   * @param fill text fill colour string
   * @param text raw label text to XML-escape and render
   * @return formatted SVG {@code <text>} element string
   */
  static String centeredText(int x, int y, String size, String fill, String text) {
    return "<text x='"
        + x
        + "' y='"
        + y
        + "' text-anchor='middle' font-size='"
        + size
        + "' fill='"
        + fill
        + "'>"
        + UnitFormatSupport.escapeSvgText(text)
        + "</text>";
  }
}
