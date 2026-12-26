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

  static void appendNail(StringBuilder svg, int cx, int cy) {
    svg.append("<circle cx='")
        .append(cx)
        .append("' cy='")
        .append(cy)
        .append("' r='1.1' fill='")
        .append(INK_COLOR)
        .append("'/>");
  }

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
