package com.shedplanner.service.service;

import java.util.Locale;

/**
 * Generates compact, parameterized Front View and Side View SVG elevation diagrams depicting the
 * finished shed project.
 */
final class ShedElevationSvgBuilder {

  private static final int SVG_CAPACITY = 1280;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 260 150' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String GROUND_LINE =
      "<line x1='15' y1='122' x2='245' y2='122' stroke='#687684' stroke-width='2'/>";
  private static final String ROOF_STROKE_END = "' stroke='#1a202c' stroke-width='1.2'/>";
  private static final String FILL_ATTR = "' fill='";
  private static final String WALL_STROKE_END = "' stroke='#4a2511' stroke-width='1.5'/>";
  private static final String METAL = "metal";
  private static final int WALL_LEFT = 55;
  private static final int WALL_WIDTH = 150;
  private static final int WALL_RIGHT = WALL_LEFT + WALL_WIDTH;
  private static final int WALL_TOP = 58;
  private static final int WALL_HIGH_TOP = 36;
  private static final int WALL_RISE_PX = WALL_TOP - WALL_HIGH_TOP;
  private static final int WALL_BOTTOM = 112;
  private static final int WALL_HEIGHT = WALL_BOTTOM - WALL_TOP;

  private ShedElevationSvgBuilder() {}

  static String buildFrontViewSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    String claddingColor = claddingFill(params.cladding());
    String roofColor = roofFill(params.roofingMaterial());
    double ridgeHeight = params.heightMeters() + calc.roofRiseM();
    String label =
        String.format(
            Locale.ROOT,
            "Front View: %.1fm W x %.1fm H (%s)",
            params.widthMeters(),
            ridgeHeight,
            params.roofType());
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    boolean isPent = lowerRoof.contains("pent");
    boolean isLean = lowerRoof.contains("lean");

    svg.append(SVG_OPEN).append(GROUND_LINE);
    appendBase(svg, params, calc.activeBearerRows(), true);
    svg.append(
        isPent
            ? "<polygon points='"
                + WALL_LEFT
                + ','
                + WALL_HIGH_TOP
                + ' '
                + WALL_RIGHT
                + ','
                + WALL_TOP
                + ' '
                + WALL_RIGHT
                + ','
                + WALL_BOTTOM
                + ' '
                + WALL_LEFT
                + ','
                + WALL_BOTTOM
                + FILL_ATTR
                + claddingColor
                + WALL_STROKE_END
            : isLean
                ? "<polygon points='"
                    + WALL_LEFT
                    + ','
                    + WALL_TOP
                    + ' '
                    + WALL_RIGHT
                    + ','
                    + WALL_HIGH_TOP
                    + ' '
                    + WALL_RIGHT
                    + ','
                    + WALL_BOTTOM
                    + ' '
                    + WALL_LEFT
                    + ','
                    + WALL_BOTTOM
                    + FILL_ATTR
                    + claddingColor
                    + WALL_STROKE_END
                : "<rect x='"
                    + WALL_LEFT
                    + "' y='"
                    + WALL_TOP
                    + "' width='"
                    + WALL_WIDTH
                    + "' height='"
                    + WALL_HEIGHT
                    + FILL_ATTR
                    + claddingColor
                    + WALL_STROKE_END);
    if (params.cladding().toLowerCase(Locale.ROOT).contains(METAL)) {
      appendMetalCladdingLines(svg, isPent, isLean);
    } else {
      appendHorizontalCladdingLines(svg, isPent, isLean);
    }
    svg.append(
            "<rect x='111' y='68' width='38' height='44' fill='#8d5b34' stroke='#3e2715' stroke-width='1.5'/>"
                + "<line x1='115' y1='72' x2='145' y2='108' stroke='#5a3a1e' stroke-width='1.2'/>"
                + "<line x1='145' y1='72' x2='115' y2='90' stroke='#5a3a1e' stroke-width='1.2'/>"
                + "<circle cx='143' cy='90' r='2' fill='#e2e8f0'/>")
        .append(frontRoofShape(params.roofType(), roofColor, claddingColor))
        .append("<text x='130' y='140' text-anchor='middle' font-size='9' fill='#1a202c'>")
        .append(escape(label))
        .append("</text>")
        .append(SVG_CLOSE);
    return svg.toString();
  }

  static String buildSideViewSvg(ShedParameters params, ShedCalculationResult calc) {
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    String claddingColor = claddingFill(params.cladding());
    String roofColor = roofFill(params.roofingMaterial());
    String label =
        String.format(
            Locale.ROOT,
            "Side View: %.1fm L x %.1fm Eaves (%s)",
            params.lengthMeters(),
            params.heightMeters(),
            params.cladding());
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    String sideRoof =
        lowerRoof.contains("pent") || lowerRoof.contains("lean")
            ? "<rect x='43' y='34' width='174' height='24' fill='"
                + roofColor
                + ROOF_STROKE_END
                + "<line x1='43' y1='38' x2='217' y2='38' stroke='#1a202c' stroke-width='0.8' opacity='0.45'/>"
                + "<line x1='43' y1='54' x2='217' y2='54' stroke='#1a202c' stroke-width='1' opacity='0.5'/>"
            : "<rect x='43' y='30' width='174' height='28' fill='"
                + roofColor
                + ROOF_STROKE_END
                + "<line x1='43' y1='34' x2='217' y2='34' stroke='#1a202c' stroke-width='1' opacity='0.5'/>";

    svg.append(SVG_OPEN).append(GROUND_LINE);
    appendBase(svg, params, calc.supportsPerBearer(), false);
    svg.append("<rect x='")
        .append(WALL_LEFT)
        .append("' y='")
        .append(WALL_TOP)
        .append("' width='")
        .append(WALL_WIDTH)
        .append("' height='")
        .append(WALL_HEIGHT)
        .append(FILL_ATTR)
        .append(claddingColor)
        .append(WALL_STROKE_END);
    if (params.cladding().toLowerCase(Locale.ROOT).contains(METAL)) {
      appendMetalCladdingLines(svg, false, false);
    } else {
      appendHorizontalCladdingLines(svg, false, false);
    }
    svg.append(
            "<rect x='110' y='70' width='40' height='24' fill='#cfe8f7' stroke='#3e2715' stroke-width='1.5'/>"
                + "<line x1='130' y1='70' x2='130' y2='94' stroke='#3e2715' stroke-width='1'/>"
                + "<line x1='110' y1='82' x2='150' y2='82' stroke='#3e2715' stroke-width='1'/>")
        .append(sideRoof)
        .append("<text x='130' y='140' text-anchor='middle' font-size='9' fill='#1a202c'>")
        .append(escape(label))
        .append("</text>")
        .append(SVG_CLOSE);
    return svg.toString();
  }

  private static void appendBase(
      StringBuilder svg, ShedParameters params, int supportCount, boolean frontView) {
    if (params.isSolidBase()) {
      svg.append(
          "<rect x='48' y='112' width='164' height='10' fill='#a0aec0' stroke='#4a5568' stroke-width='1'/>");
      return;
    }
    svg.append(
        "<rect x='52' y='111' width='156' height='5' fill='#8b5a2b' stroke='#4a2511' stroke-width='0.8'/>");
    int count = Math.max(2, Math.min(8, supportCount));
    boolean screws = params.usesGroundScrews();
    for (int i = 0; i < count; i++) {
      int x = WALL_LEFT + 6 + i * (WALL_WIDTH - 12) / (count - 1);
      if (screws) {
        svg.append("<circle cx='")
            .append(x)
            .append("' cy='120' r='3.5' fill='#2b6cb0' stroke='#1a365d'/>");
      } else {
        svg.append("<rect x='")
            .append(x - 4)
            .append("' y='116' width='8' height='6' fill='#718096' stroke='#2d3748'/>");
      }
    }
    if (frontView && count == 2) {
      svg.append("<rect x='126' y='116' width='8' height='6' fill='none' opacity='0'/>");
    }
  }

  private static void appendMetalCladdingLines(StringBuilder svg, boolean isPent, boolean isLean) {
    for (int x = WALL_LEFT + 15; x < WALL_RIGHT; x += 15) {
      int offset = (x - WALL_LEFT) * WALL_RISE_PX / WALL_WIDTH;
      int y1 = isPent ? WALL_HIGH_TOP + offset : isLean ? WALL_TOP - offset : WALL_TOP;
      svg.append("<line x1='")
          .append(x)
          .append("' y1='")
          .append(y1)
          .append("' x2='")
          .append(x)
          .append("' y2='")
          .append(WALL_BOTTOM)
          .append("' stroke='#4a5568' stroke-width='0.7' opacity='0.5'/>");
    }
  }

  private static void appendHorizontalCladdingLines(
      StringBuilder svg, boolean isPent, boolean isLean) {
    int startY = isPent || isLean ? WALL_HIGH_TOP + 4 : WALL_TOP + 9;
    for (int y = startY; y < WALL_BOTTOM; y += 9) {
      int x1 = WALL_LEFT;
      int x2 = WALL_RIGHT;
      if (y < WALL_TOP) {
        int span = (y - WALL_HIGH_TOP) * WALL_WIDTH / WALL_RISE_PX;
        x1 = isLean ? WALL_RIGHT - span : WALL_LEFT;
        x2 = isPent ? WALL_LEFT + span : WALL_RIGHT;
      }
      svg.append("<line x1='")
          .append(x1)
          .append("' y1='")
          .append(y)
          .append("' x2='")
          .append(x2)
          .append("' y2='")
          .append(y)
          .append("' stroke='#6b4423' stroke-width='0.6' opacity='0.45'/>");
    }
  }

  private static String frontRoofShape(String roofType, String roofColor, String claddingColor) {
    String lower = roofType.toLowerCase(Locale.ROOT);
    if (lower.contains("pent")) {
      return "<polygon points='43,28 217,54 217,60 43,34' fill='" + roofColor + ROOF_STROKE_END;
    }
    if (lower.contains("lean")) {
      return "<polygon points='43,54 217,28 217,34 43,60' fill='" + roofColor + ROOF_STROKE_END;
    }
    if (lower.contains("barn") || lower.contains("gambrel")) {
      return "<polygon points='46,58 76,30 130,18 184,30 214,58' fill='"
          + claddingColor
          + "' stroke='#4a2511' stroke-width='1.2'/>"
          + "<polyline points='43,59 76,29 130,17 184,29 217,59' fill='none' stroke='"
          + roofColor
          + "' stroke-width='4.5'/>";
    }
    return "<polygon points='46,58 130,24 214,58' fill='"
        + claddingColor
        + "' stroke='#4a2511' stroke-width='1.2'/>"
        + "<polyline points='43,59 130,23 217,59' fill='none' stroke='"
        + roofColor
        + "' stroke-width='4.5'/>";
  }

  private static String claddingFill(String cladding) {
    String lower = cladding.toLowerCase(Locale.ROOT);
    if (lower.contains(METAL)) {
      return "#a0aec0";
    }
    if (lower.contains("log")) {
      return "#b87a4b";
    }
    if (lower.contains("feather")) {
      return "#c89666";
    }
    return "#d6ab7c";
  }

  private static String roofFill(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("epdm")) {
      return "#2d3748";
    }
    if (lower.contains(METAL)) {
      return "#4a5568";
    }
    if (lower.contains("shingle")) {
      return "#744210";
    }
    if (lower.contains("liquid")) {
      return "#2c5282";
    }
    return "#3f4a56";
  }

  private static String escape(String raw) {
    return raw.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "");
  }
}
