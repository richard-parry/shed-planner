package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.ElevationSlope.WALL_BOTTOM;
import static com.shedplanner.planner.service.ElevationSlope.WALL_HEIGHT;
import static com.shedplanner.planner.service.ElevationSlope.WALL_LEFT;
import static com.shedplanner.planner.service.ElevationSlope.WALL_RIGHT;
import static com.shedplanner.planner.service.ElevationSlope.WALL_TOP;
import static com.shedplanner.planner.service.ElevationSlope.WALL_WIDTH;

import java.util.Locale;

/**
 * Generates compact, parameterized Front View and Side View SVG elevation diagrams with blueprint
 * dimensions depicting the finished shed project.
 */
final class ShedElevationSvgBuilder {

  private static final int SVG_CAPACITY = 2048;
  private static final int LEFT_DIM_X = 32;
  private static final int RIGHT_DIM_X = 248;
  private static final int BOTTOM_DIM_Y = 132;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 280 178' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String RECT_OPEN = "<rect x='";
  private static final String LINE_OPEN = "<line x1='";
  private static final String GROUND_LINE =
      "<line x1='25' y1='122' x2='255' y2='122' stroke='#687684' stroke-width='2'/>";
  private static final String ROOF_STROKE_END = "' stroke='#1a202c' stroke-width='1.2'/>";
  private static final String FILL_ATTR = "' fill='";
  private static final String WALL_STROKE_END = "' stroke='#4a2511' stroke-width='1.5'/>";
  private static final String METAL = "metal";
  private static final String FLAT_LEVEL_CAP_SUFFIX =
      "<line x1='53' y1='49' x2='227' y2='49' stroke='#1a202c' stroke-width='0.8' opacity='0.45'/>";

  private ShedElevationSvgBuilder() {}

  static String buildFrontViewSvg(ShedParameters params, ShedCalculationResult calc) {
    double ridgeHeight = params.heightMeters() + calc.roofRiseM();
    double frontSpan = params.frontWallLengthMeters();
    String axisTag = params.isFrontOnLengthWall() ? "L" : "W";
    String label =
        params.isFlatRoof()
            ? String.format(
                Locale.ROOT,
                "Front View: %.1fm %s x %.1fm H (Flat %.1f deg)",
                frontSpan,
                axisTag,
                ridgeHeight,
                calc.roofPitchDegrees())
            : String.format(
                Locale.ROOT,
                "Front View: %.1fm %s x %.1fm H (%s)",
                frontSpan,
                axisTag,
                ridgeHeight,
                params.roofType());
    String imperialLabel =
        String.format(
            Locale.ROOT,
            "(%s %s x %s H)",
            UnitFormatSupport.formatFeetInches(frontSpan),
            axisTag,
            UnitFormatSupport.formatFeetInches(ridgeHeight));
    String claddingColor = ElevationSlope.claddingFill(params.cladding());
    String roofColor = ElevationSlope.roofFill(params.roofingMaterial());
    int supportCount =
        params.isFrontOnLengthWall() ? calc.supportsPerBearer() : calc.activeBearerRows();
    String roofSvg =
        params.isFrontOnLengthWall()
            ? sideRoofShape(params, roofColor)
            : frontRoofShape(params, roofColor, claddingColor);
    return buildElevation(
        params,
        calc,
        ElevationSlope.forFrontView(params),
        supportCount,
        true,
        claddingColor,
        roofSvg,
        label,
        imperialLabel);
  }

  static String buildSideViewSvg(ShedParameters params, ShedCalculationResult calc) {
    double sideSpan = params.sideWallLengthMeters();
    String axisTag = params.isFrontOnLengthWall() ? "W" : "L";
    String label =
        String.format(
            Locale.ROOT,
            "Side View: %.1fm %s x %.1fm Eaves (%s)",
            sideSpan,
            axisTag,
            params.heightMeters(),
            params.cladding());
    String imperialLabel =
        String.format(
            Locale.ROOT,
            "(%s %s x %s Eaves)",
            UnitFormatSupport.formatFeetInches(sideSpan),
            axisTag,
            UnitFormatSupport.formatFeetInches(params.heightMeters()));
    String claddingColor = ElevationSlope.claddingFill(params.cladding());
    String roofColor = ElevationSlope.roofFill(params.roofingMaterial());
    int supportCount =
        params.isFrontOnLengthWall() ? calc.activeBearerRows() : calc.supportsPerBearer();
    String roofSvg =
        params.isFrontOnLengthWall()
            ? frontRoofShape(params, roofColor, claddingColor)
            : sideRoofShape(params, roofColor);
    return buildElevation(
        params,
        calc,
        ElevationSlope.forSideView(params),
        supportCount,
        false,
        claddingColor,
        roofSvg,
        label,
        imperialLabel);
  }

  private static String buildElevation(
      ShedParameters params,
      ShedCalculationResult calc,
      ElevationSlope slope,
      int supportCount,
      boolean frontView,
      String claddingColor,
      String roofSvg,
      String metricLabel,
      String imperialLabel) {
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(SVG_OPEN).append(GROUND_LINE);
    appendBase(svg, params, supportCount);
    appendWall(svg, slope, claddingColor, params.cladding());
    appendOpenings(svg, ElevationSlope.resolveOpenings(params, frontView));
    svg.append(roofSvg);
    appendElevationDimensions(svg, params, calc, slope, frontView);
    svg.append("<text x='140' y='158' text-anchor='middle' font-size='8.5' fill='#1a202c'>")
        .append(UnitFormatSupport.escapeSvgText(metricLabel))
        .append("</text><text x='140' y='170' text-anchor='middle' font-size='8' fill='#4a5568'>")
        .append(UnitFormatSupport.escapeSvgText(imperialLabel))
        .append("</text>")
        .append(SVG_CLOSE);
    return svg.toString();
  }

  private static void appendElevationDimensions(
      StringBuilder svg,
      ShedParameters params,
      ShedCalculationResult calc,
      ElevationSlope slope,
      boolean frontView) {
    double span = frontView ? params.frontWallLengthMeters() : params.sideWallLengthMeters();
    String bottomLabel =
        (frontView ? (params.isFrontOnLengthWall() ? "Front: " : "Width: ") : "Depth: ")
            + UnitFormatSupport.formatDualMeters(span);
    appendDim(svg, WALL_LEFT, BOTTOM_DIM_Y, WALL_RIGHT, BOTTOM_DIM_Y, 9, bottomLabel);

    double eavesM = params.heightMeters();
    double peakM = eavesM + calc.roofRiseM();
    boolean leftIsHigh = slope == ElevationSlope.PENT || slope == ElevationSlope.FLAT;
    if (leftIsHigh) {
      appendDim(
          svg,
          LEFT_DIM_X,
          slope.leftTop,
          LEFT_DIM_X,
          WALL_BOTTOM,
          -6,
          "High: " + UnitFormatSupport.formatDualMeters(peakM));
      appendDim(
          svg,
          RIGHT_DIM_X,
          slope.rightTop,
          RIGHT_DIM_X,
          WALL_BOTTOM,
          9,
          "Low: " + UnitFormatSupport.formatDualMeters(eavesM));
      return;
    }
    int peakTopY =
        slope == ElevationSlope.LEAN_TO
            ? 34
            : params.isFlatRoof() ? 42 : frontView == params.isFrontOnLengthWall() ? 30 : 24;
    appendDim(
        svg,
        LEFT_DIM_X,
        slope.leftTop,
        LEFT_DIM_X,
        WALL_BOTTOM,
        -6,
        "Side: " + UnitFormatSupport.formatDualMeters(eavesM));
    appendDim(
        svg,
        RIGHT_DIM_X,
        peakTopY,
        RIGHT_DIM_X,
        WALL_BOTTOM,
        9,
        "Height: " + UnitFormatSupport.formatDualMeters(peakM));
  }

  private static void appendWall(
      StringBuilder svg, ElevationSlope slope, String claddingColor, String cladding) {
    if (slope.isSloped()) {
      svg.append("<polygon points='")
          .append(WALL_LEFT)
          .append(',')
          .append(slope.leftTop)
          .append(' ')
          .append(WALL_RIGHT)
          .append(',')
          .append(slope.rightTop)
          .append(' ')
          .append(WALL_RIGHT)
          .append(',')
          .append(WALL_BOTTOM)
          .append(' ')
          .append(WALL_LEFT)
          .append(',')
          .append(WALL_BOTTOM)
          .append(FILL_ATTR)
          .append(claddingColor)
          .append(WALL_STROKE_END);
    } else {
      svg.append(RECT_OPEN)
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
    }
    if (cladding.toLowerCase(Locale.ROOT).contains(METAL)) {
      for (int x = WALL_LEFT + 15; x < WALL_RIGHT; x += 15) {
        svg.append(LINE_OPEN)
            .append(x)
            .append("' y1='")
            .append(slope.verticalLineTopY(x))
            .append("' x2='")
            .append(x)
            .append("' y2='")
            .append(WALL_BOTTOM)
            .append("' stroke='#4a5568' stroke-width='0.7' opacity='0.5'/>");
      }
      return;
    }
    for (int y = slope.startY(); y < WALL_BOTTOM; y += 9) {
      int[] bounds = slope.horizontalBounds(y);
      svg.append(LINE_OPEN)
          .append(bounds[0])
          .append("' y1='")
          .append(y)
          .append("' x2='")
          .append(bounds[1])
          .append("' y2='")
          .append(y)
          .append("' stroke='#6b4423' stroke-width='0.6' opacity='0.45'/>");
    }
  }

  private static void appendOpenings(StringBuilder svg, ElevationSlope.OpeningPositions positions) {
    int doorX = positions.doorX();
    int winX = positions.winX();
    if (doorX >= 0) {
      svg.append(RECT_OPEN)
          .append(doorX)
          .append(
              "' y='68' width='38' height='44' fill='#8d5b34' stroke='#3e2715'"
                  + " stroke-width='1.5'/>")
          .append(LINE_OPEN)
          .append(doorX + 4)
          .append("' y1='72' x2='")
          .append(doorX + 34)
          .append("' y2='108' stroke='#5a3a1e' stroke-width='1.2'/>")
          .append(LINE_OPEN)
          .append(doorX + 34)
          .append("' y1='72' x2='")
          .append(doorX + 4)
          .append("' y2='90' stroke='#5a3a1e' stroke-width='1.2'/><circle cx='")
          .append(doorX + 32)
          .append("' cy='90' r='2' fill='#e2e8f0'/>");
    }
    if (winX >= 0) {
      svg.append(RECT_OPEN)
          .append(winX)
          .append(
              "' y='70' width='40' height='24' fill='#cfe8f7' stroke='#3e2715'"
                  + " stroke-width='1.5'/>")
          .append(LINE_OPEN)
          .append(winX + 20)
          .append("' y1='70' x2='")
          .append(winX + 20)
          .append("' y2='94' stroke='#3e2715' stroke-width='1'/>")
          .append(LINE_OPEN)
          .append(winX)
          .append("' y1='82' x2='")
          .append(winX + 40)
          .append("' y2='82' stroke='#3e2715' stroke-width='1'/>");
    }
  }

  private static void appendBase(StringBuilder svg, ShedParameters params, int supportCount) {
    if (params.isSolidBase()) {
      svg.append(
          "<rect x='58' y='112' width='164' height='10' fill='#a0aec0' stroke='#4a5568'"
              + " stroke-width='1'/>");
      return;
    }
    svg.append(
        "<rect x='62' y='111' width='156' height='5' fill='#8b5a2b' stroke='#4a2511'"
            + " stroke-width='0.8'/>");
    int count = Math.max(2, Math.min(8, supportCount));
    boolean screws = params.usesGroundScrews();
    boolean quickJack = params.usesQuickJack();
    for (int i = 0; i < count; i++) {
      int x = WALL_LEFT + 6 + i * (WALL_WIDTH - 12) / (count - 1);
      if (quickJack) {
        svg.append(LINE_OPEN)
            .append(x)
            .append("' y1='115' x2='")
            .append(x)
            .append("' y2='121' stroke='#2c4c3b' stroke-width='2'/>")
            .append(RECT_OPEN)
            .append(x - 6)
            .append("' y='119' width='12' height='3' fill='#2c4c3b' stroke='#1a202c'/>");
      } else if (screws) {
        svg.append("<circle cx='")
            .append(x)
            .append("' cy='120' r='3.5' fill='#2b6cb0' stroke='#1a365d'/>");
      } else {
        svg.append(RECT_OPEN)
            .append(x - 4)
            .append("' y='116' width='8' height='6' fill='#718096' stroke='#2d3748'/>");
      }
    }
  }

  private static String sideRoofShape(ShedParameters params, String roofColor) {
    if (params.isFlatRoofAlongLength()) {
      return "<polygon points='53,42 227,50 227,58 53,50' fill='" + roofColor + ROOF_STROKE_END;
    }
    if (params.isFlatRoof()) {
      return "<rect x='53' y='44' width='174' height='14' fill='"
          + roofColor
          + ROOF_STROKE_END
          + FLAT_LEVEL_CAP_SUFFIX;
    }
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    if (lowerRoof.contains("pent") || lowerRoof.contains("lean")) {
      return "<rect x='53' y='34' width='174' height='24' fill='"
          + roofColor
          + ROOF_STROKE_END
          + "<line x1='53' y1='38' x2='227' y2='38' stroke='#1a202c' stroke-width='0.8'"
          + " opacity='0.45'/><line x1='53' y1='54' x2='227' y2='54' stroke='#1a202c'"
          + " stroke-width='1' opacity='0.5'/>";
    }
    return "<rect x='53' y='30' width='174' height='28' fill='"
        + roofColor
        + ROOF_STROKE_END
        + "<line x1='53' y1='34' x2='227' y2='34' stroke='#1a202c' stroke-width='1'"
        + " opacity='0.5'/>";
  }

  private static String frontRoofShape(
      ShedParameters params, String roofColor, String claddingColor) {
    if (params.isFlatRoofAlongLength()) {
      return "<rect x='53' y='44' width='174' height='14' fill='"
          + roofColor
          + ROOF_STROKE_END
          + FLAT_LEVEL_CAP_SUFFIX;
    }
    if (params.isFlatRoof()) {
      return "<polygon points='53,42 227,50 227,58 53,50' fill='" + roofColor + ROOF_STROKE_END;
    }
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    if (lowerRoof.contains("pent")) {
      return "<polygon points='53,28 227,54 227,60 53,34' fill='" + roofColor + ROOF_STROKE_END;
    }
    if (lowerRoof.contains("lean")) {
      return "<polygon points='53,54 227,28 227,34 53,60' fill='" + roofColor + ROOF_STROKE_END;
    }
    if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      return "<polygon points='56,58 86,30 140,18 194,30 224,58' fill='"
          + claddingColor
          + "' stroke='#4a2511' stroke-width='1.2'/>"
          + "<polyline points='53,59 86,29 140,17 194,29 227,59' fill='none' stroke='"
          + roofColor
          + "' stroke-width='4.5'/>";
    }
    return "<polygon points='56,58 140,24 224,58' fill='"
        + claddingColor
        + "' stroke='#4a2511' stroke-width='1.2'/>"
        + "<polyline points='53,59 140,23 227,59' fill='none' stroke='"
        + roofColor
        + "' stroke-width='4.5'/>";
  }

  private static void appendDim(
      StringBuilder svg, int x1, int y1, int x2, int y2, int textOffset, String label) {
    svg.append("<path d='");
    if (y1 == y2) {
      int mx = (x1 + x2) / 2;
      int ty = y1 + textOffset;
      svg.append('M')
          .append(x1)
          .append(' ')
          .append(y1 - 3)
          .append("v6M")
          .append(x2)
          .append(' ')
          .append(y1 - 3)
          .append("v6M")
          .append(x1)
          .append(' ')
          .append(y1)
          .append('H')
          .append(x2)
          .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/><text x='")
          .append(mx)
          .append("' y='")
          .append(ty)
          .append("' text-anchor='middle' font-size='6.8' fill='#2d3748'>");
    } else {
      int tx = x1 + textOffset;
      int my = (y1 + y2) / 2;
      svg.append('M')
          .append(x1 - 3)
          .append(' ')
          .append(y1)
          .append("h6M")
          .append(x1 - 3)
          .append(' ')
          .append(y2)
          .append("h6M")
          .append(x1)
          .append(' ')
          .append(y1)
          .append('V')
          .append(y2)
          .append("' stroke='#2d3748' stroke-width='0.8' fill='none'/><text x='")
          .append(tx)
          .append("' y='")
          .append(my)
          .append("' text-anchor='middle' font-size='6.8' fill='#2d3748' transform='rotate(-90 ")
          .append(tx)
          .append(' ')
          .append(my)
          .append(")'>");
    }
    svg.append(UnitFormatSupport.escapeSvgText(label)).append("</text>");
  }
}
