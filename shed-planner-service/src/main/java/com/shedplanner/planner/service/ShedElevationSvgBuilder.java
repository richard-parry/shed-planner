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
@SuppressWarnings("PMD.GodClass")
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

  /**
   * Generates the front elevation SVG showing cladding, base supports, front openings, roof
   * profile, and overall dimensions.
   *
   * <p>Computes ridge height ({@code heightMeters + roofRiseM}), front wall span, and axis tag
   * ({@code "L"} or {@code "W"}), resolves cladding and roof finish hex colours via {@link
   * ShedFinishSpec}, chooses front-view roof geometry ({@link #sideRoofShape(ShedParameters,
   * String)} when the front sits on the length wall, otherwise {@link
   * #frontRoofShape(ShedParameters, String, String)}), and delegates rendering to {@link
   * #buildElevation(ShedParameters, ShedCalculationResult, ElevationSlope, int, boolean, String,
   * String, String, String)}.
   *
   * @param params validated shed parameters
   * @param calc calculated engineering results
   * @return complete SVG markup string for the front elevation view
   */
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
    String claddingColor = params.finishSpec().resolveCladdingHex(params.cladding());
    String roofColor = params.finishSpec().resolveRoofHex(params.roofingMaterial());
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

  /**
   * Generates the side elevation SVG showing cladding, base supports, side openings, roof profile,
   * and eaves/peak dimensions.
   *
   * <p>Formats metric and imperial side-view labels from {@code sideWallLengthMeters()} and eaves
   * height, resolves cladding and roof hex colours via {@link ShedFinishSpec}, selects the
   * orthogonal support count and roof shape relative to {@link #buildFrontViewSvg(ShedParameters,
   * ShedCalculationResult)}, and delegates assembly to {@link #buildElevation(ShedParameters,
   * ShedCalculationResult, ElevationSlope, int, boolean, String, String, String, String)}.
   *
   * @param params validated shed parameters
   * @param calc calculated engineering results
   * @return complete SVG markup string for the side elevation view
   */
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
    String claddingColor = params.finishSpec().resolveCladdingHex(params.cladding());
    String roofColor = params.finishSpec().resolveRoofHex(params.roofingMaterial());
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

  /**
   * Assembles a complete front or side elevation SVG from its shared structural layers.
   *
   * <p>Opens a {@code 280x178} SVG canvas with a ground line, draws the foundation/base via {@link
   * #appendBase(StringBuilder, ShedParameters, int)}, draws the wall and cladding texture via
   * {@link #appendWall(StringBuilder, ElevationSlope, String, String, boolean)}, overlays wall
   * openings via {@code ElevationOpeningSvgRenderer.appendOpenings}, appends {@code roofSvg} and
   * optional gutter/downpipe lines, adds dimension lines, and writes escaped metric and imperial
   * footer labels.
   *
   * @param params validated shed parameters
   * @param calc calculated engineering results
   * @param slope wall top-edge slope geometry for the rendered view
   * @param supportCount number of base support piers/screws/jacks to draw under the floor
   * @param frontView {@code true} for the front elevation, {@code false} for the side elevation
   * @param claddingColor resolved SVG hex fill colour for the cladding
   * @param roofSvg pre-built SVG elements representing the roof silhouette
   * @param metricLabel escaped metric summary text placed in the primary footer line
   * @param imperialLabel escaped imperial summary text placed in the secondary footer line
   * @return complete SVG markup string
   */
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
    appendWall(svg, slope, claddingColor, params.cladding(), params.isVerticalCladding());
    ElevationOpeningSvgRenderer.appendOpenings(svg, params, calc, frontView);
    svg.append(roofSvg);
    if (params.includeGuttering()) {
      svg.append(
          "<line x1='51' y1='58' x2='229' y2='58' stroke='#1a202c' stroke-width='2.4'/>"
              + "<line x1='224' y1='58' x2='224' y2='121' stroke='#2d3748' stroke-width='2'/>");
    }
    appendElevationDimensions(svg, params, calc, slope, frontView);
    svg.append("<text x='140' y='158' text-anchor='middle' font-size='8.5' fill='#1a202c'>")
        .append(UnitFormatSupport.escapeSvgText(metricLabel))
        .append("</text><text x='140' y='170' text-anchor='middle' font-size='8' fill='#4a5568'>")
        .append(UnitFormatSupport.escapeSvgText(imperialLabel))
        .append("</text>")
        .append(SVG_CLOSE);
    return svg.toString();
  }

  /**
   * Appends bottom span and left/right height dimension lines to an elevation SVG.
   *
   * <p>Draws the horizontal span dimension along {@code BOTTOM_DIM_Y} labeled {@code "Front:"},
   * {@code "Width:"}, or {@code "Depth:"}. When {@code slope} is {@code ElevationSlope.PENT} or
   * {@code ElevationSlope.FLAT}, labels the left edge as {@code "High:"} (peak) and the right edge
   * as {@code "Low:"} (eaves); otherwise labels the left edge as {@code "Side:"} (eaves) and the
   * right edge with the view-dependent peak coordinate as {@code "Height:"}.
   *
   * @param svg target SVG builder
   * @param params validated shed parameters
   * @param calc calculated engineering results supplying roof rise
   * @param slope slope geometry of the rendered elevation wall
   * @param frontView {@code true} for front view, {@code false} for side view
   */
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

  /**
   * Appends the elevation wall silhouette and directional cladding grain or seam lines.
   *
   * <p>Draws either a sloped polygon or a level rectangle bounded by {@code ElevationSlope}
   * coordinates and filled with {@code claddingColor}. Overlays vertical seams every 15px for metal
   * cladding, vertical board lines every 12px when {@code verticalCladding} is {@code true}, or
   * horizontal weatherboard lines every 9px bounded by {@code ElevationSlope.horizontalBounds}
   * otherwise.
   *
   * @param svg target SVG builder
   * @param slope slope geometry defining wall bounds and line endpoints
   * @param claddingColor SVG fill colour hex string
   * @param cladding cladding material description used to detect metal panels
   * @param verticalCladding {@code true} for vertical timber boards, {@code false} for horizontal
   */
  private static void appendWall(
      StringBuilder svg,
      ElevationSlope slope,
      String claddingColor,
      String cladding,
      boolean verticalCladding) {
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
    if (verticalCladding) {
      for (int x = WALL_LEFT + 12; x < WALL_RIGHT; x += 12) {
        svg.append(LINE_OPEN)
            .append(x)
            .append("' y1='")
            .append(slope.verticalLineTopY(x))
            .append("' x2='")
            .append(x)
            .append("' y2='")
            .append(WALL_BOTTOM)
            .append("' stroke='#6b4423' stroke-width='0.6' opacity='0.45'/>");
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

  /**
   * Appends the foundation/base silhouette below the wall in an elevation SVG.
   *
   * <p>For solid bases, draws a single concrete slab rectangle resting on the ground line. For
   * suspended bases, draws a timber bearer strip and {@code supportCount} (clamped to {@code [2,
   * 8]}) evenly spaced supports styled as green QuickJack legs and pads, blue ground-screw heads,
   * or grey concrete blocks.
   *
   * @param svg target SVG builder
   * @param params validated shed parameters indicating base type
   * @param supportCount raw number of supports along this elevation axis
   */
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

  /**
   * Builds the SVG roof silhouette when viewing along the roof slope profile (typically the side
   * elevation, or the front elevation when rotated onto the length wall).
   *
   * <p>Returns a tapered fascia polygon when {@code isFlatRoofAlongLength()} is {@code true}, a
   * low-profile flat roof rectangle with cap line for standard flat roofs, a taller pitched band
   * with ridge/fascia lines for pent or lean-to roofs, or an apex roof band with ridge line for
   * dual-pitch roofs.
   *
   * @param params validated shed parameters
   * @param roofColor SVG fill colour hex string for the roof covering
   * @return SVG element string representing the roof in side profile
   */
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

  /**
   * Builds the SVG roof silhouette when viewing the gable or sloped front face of the roof.
   *
   * <p>Handles flat-along-length level bands, flat pitched strips, pent slopes, directional lean-to
   * slopes (flipping high side based on {@code isFrontOnLengthWall()}), twin-pitch barn/gambrel
   * gables filled with {@code claddingColor} and outlined with {@code roofColor}, and standard
   * triangular apex gables.
   *
   * @param params validated shed parameters
   * @param roofColor SVG stroke/fill colour hex string for the roof covering
   * @param claddingColor SVG fill colour hex string for gable wall infill
   * @return SVG element string representing the gable or sloped roof face
   */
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
    if (params.isLeanToRoof()) {
      return params.isFrontOnLengthWall()
          ? "<polygon points='53,54 215,30 215,36 53,60' fill='" + roofColor + ROOF_STROKE_END
          : "<polygon points='65,30 227,54 227,60 65,36' fill='" + roofColor + ROOF_STROKE_END;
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

  /**
   * Appends a horizontal or vertical CAD-style dimension line and escaped label to an elevation
   * SVG.
   *
   * <p>When {@code y1 == y2}, emits a horizontal line with end ticks and a centred text label
   * offset vertically by {@code textOffset}. Otherwise emits a vertical line with end ticks and a
   * -90-degree rotated text label offset horizontally by {@code textOffset}, escaping {@code label}
   * via {@code UnitFormatSupport.escapeSvgText}.
   *
   * @param svg target SVG builder
   * @param x1 start X coordinate
   * @param y1 start Y coordinate
   * @param x2 end X coordinate
   * @param y2 end Y coordinate
   * @param textOffset signed pixel offset perpendicular to the dimension line
   * @param label plain-text dimension label to escape and display
   */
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
