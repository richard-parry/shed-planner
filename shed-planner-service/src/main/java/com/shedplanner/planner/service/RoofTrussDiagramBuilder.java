package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.SvgBlueprintPrimitives.ACCENT_BLUE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.FONT_FOOTNOTE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.FONT_MED;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.FONT_SMALL;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.GUSSET_FILL;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.GUSSET_STROKE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.INK_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.MUTED_COLOR;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.TIMBER_STROKE;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendDimH;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendDimV;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendGussetBox;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendLine;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.appendNail;
import static com.shedplanner.planner.service.SvgBlueprintPrimitives.centeredText;

import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import java.util.Locale;

/**
 * Generates compact, blueprint-style SVG construction diagrams for roof trusses, gusset joints,
 * birdsmouth notches, and truss layout/bracing plans.
 */
final class RoofTrussDiagramBuilder {

  private static final int SVG_CAPACITY = 2048;
  private static final int MAX_PLAN_TRUSSES = 10;
  private static final double GAMBREL_LOWER_RUN_RATIO = 0.125;
  private static final double GAMBREL_COLLAR_RATIO = 0.75;
  private static final String SVG_OPEN =
      "<svg viewBox='0 0 280 154' xmlns='http://www.w3.org/2000/svg'>";
  private static final String BIRDSMOUTH_SVG_OPEN =
      "<svg viewBox='0 0 280 174' xmlns='http://www.w3.org/2000/svg'>";
  private static final String SVG_CLOSE = "</svg>";
  private static final String DASH_4_3 = "' stroke-dasharray='4,3'/>";
  private static final double BM_PLATE_OUTER_X = 108.0;
  private static final double BM_PLATE_W = 54.0;
  private static final double BM_PLATE_TOP_Y = 86.0;
  private static final double BM_RAFTER_DEPTH_PX = 34.0;
  private static final double BM_MAX_THIRD_PX = BM_RAFTER_DEPTH_PX / 3.0;
  private static final String RED_LINE_FMT =
      "<line x1='%.1f' y1='%.1f' x2='%.1f' y2='%.1f' stroke='#c62828'";

  private RoofTrussDiagramBuilder() {}

  /**
   * Renders a blueprint-style SVG diagram of an assembled Apex roof truss.
   *
   * <p>Draws wall-plate bearings, pitched rafters with 300mm overhangs, ceiling/eaves tie, optional
   * collar tie, peak OSB gusset polygon with fixing nail markers, span/rise dimension lines, and
   * summary annotations showing truss count, rafter cut length, section, and gusset totals.
   *
   * @param params parsed shed parameters providing shed width
   * @param calc computed calculation result providing rise, rafter length, count, and section
   * @return complete inline {@code <svg>} markup string for the Apex truss diagram
   */
  static String buildApexTrussSvg(ShedParameters params, ShedCalculationResult calc) {
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int riseMm = (int) Math.round(calc.roofRiseM() * 1000.0);
    int rafterMm = (int) Math.round(calc.rafterCutLengthM() * 1000.0);
    int pairs = calc.rafterMemberCount() / 2;

    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(
        SVG_OPEN
            + "<rect x='54' y='96' width='12' height='8' fill='#a0aec0' stroke='#4a5568'/>"
            + "<rect x='214' y='96' width='12' height='8' fill='#a0aec0' stroke='#4a5568'/>");
    appendLine(svg, 38, 102, 140, 32, TIMBER_STROKE, "5");
    appendLine(svg, 242, 102, 140, 32, TIMBER_STROKE, "5");
    appendLine(svg, 56, 94, 224, 94, "#6b4423", "4");
    svg.append("<line x1='96' y1='64' x2='184' y2='64' stroke='")
        .append(ACCENT_BLUE)
        .append("' stroke-width='1.5")
        .append(DASH_4_3)
        .append("<polygon points='118,52 140,29 162,52' fill='")
        .append(GUSSET_FILL)
        .append("' stroke='")
        .append(GUSSET_STROKE)
        .append("' stroke-width='1'/>");
    appendNail(svg, 129, 47);
    appendNail(svg, 136, 40);
    appendNail(svg, 144, 40);
    appendNail(svg, 151, 47);
    appendNail(svg, 132, 49);
    appendNail(svg, 148, 49);
    appendDimH(
        svg, 60, 220, 114, 9, "Span: " + UnitFormatSupport.formatDualMeters(widthMm / 1000.0));
    appendDimV(svg, 250, 32, 94, 6, "Rise: " + riseMm + "mm");
    svg.append(centeredText(140, 21, "6.8", INK_COLOR, "22.5 deg peak cut | OSB gusset both faces"))
        .append(centeredText(140, 61, FONT_SMALL, ACCENT_BLUE, "Optional collar tie"))
        .append(
            centeredText(
                140,
                90,
                FONT_MED,
                "#2d3748",
                "Ceiling/eaves tie: " + widthMm + "mm (prevents wall spread)"))
        .append(centeredText(48, 108, "5.8", MUTED_COLOR, "300mm"))
        .append(
            centeredText(
                140,
                135,
                "8.3",
                INK_COLOR,
                String.format(
                    Locale.ROOT,
                    "%dx Apex Trusses | Rafter %dmm | %s",
                    pairs,
                    rafterMm,
                    calc.rafterSection().displayLabel())))
        .append(
            centeredText(
                140,
                147,
                FONT_FOOTNOTE,
                MUTED_COLOR,
                "Peak gussets: " + (pairs * 2) + "x OSB/ply (~350x180mm, D4 glue + fixings)"))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  /**
   * Renders a blueprint-style SVG diagram of a Barn (Gambrel) roof truss jig and assembly.
   *
   * <p>Computes jig baseline width, knuckle inset and height, peak rise, and collar tie span, then
   * renders the jig baseline with locator blocks, 60-degree lower and 20-degree upper rafters,
   * knuckle and peak OSB gusset boxes, dimension callouts, and lower/upper cut-length summary text.
   *
   * @param params parsed shed parameters providing shed width
   * @param calc computed calculation result providing rise, rafter lengths, and member counts
   * @return complete inline {@code <svg>} markup string for the Gambrel truss diagram
   */
  static String buildGambrelTrussSvg(ShedParameters params, ShedCalculationResult calc) {
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int lowerRunMm = (int) Math.round(widthMm * GAMBREL_LOWER_RUN_RATIO);
    int lowerRiseMm =
        (int)
            Math.round(
                lowerRunMm * Math.tan(Math.toRadians(RoofPlanCalculator.GAMBREL_LOWER_PITCH_DEG)));
    int totalRiseMm = (int) Math.round(calc.roofRiseM() * 1000.0);
    int collarMm = (int) Math.round(widthMm * GAMBREL_COLLAR_RATIO);
    int pairs = calc.rafterMemberCount() / 2;

    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(
        SVG_OPEN
            + "<line x1='38' y1='100' x2='242' y2='100' stroke='#64748b' stroke-width='1.2"
            + DASH_4_3
            + "<rect x='46' y='98' width='8' height='6' fill='#cbd5e1' stroke='#475569'/>"
            + "<rect x='226' y='98' width='8' height='6' fill='#cbd5e1' stroke='#475569'/>");
    appendLine(svg, 56, 98, 86, 48, TIMBER_STROKE, "5");
    appendLine(svg, 224, 98, 194, 48, TIMBER_STROKE, "5");
    appendLine(svg, 86, 48, 140, 26, TIMBER_STROKE, "5");
    appendLine(svg, 194, 48, 140, 26, TIMBER_STROKE, "5");
    appendLine(svg, 84, 52, 196, 52, ACCENT_BLUE, "3.5");
    appendGussetBox(svg, 77, 41, 20, 18);
    appendGussetBox(svg, 183, 41, 20, 18);
    appendGussetBox(svg, 127, 20, 26, 15);
    appendDimH(svg, 56, 224, 114, 9, "Jig baseline: " + widthMm + "mm");
    appendDimV(svg, 248, 26, 98, 6, "Peak: " + totalRiseMm + "mm");
    appendDimV(svg, 36, 48, 98, -5, "Knuckle: " + lowerRiseMm + "mm");
    svg.append(centeredText(140, 16, "6.8", INK_COLOR, "20 deg peak | 3x OSB gussets both faces"))
        .append(centeredText(62, 71, FONT_SMALL, GUSSET_STROKE, "60°"))
        .append(centeredText(218, 71, FONT_SMALL, GUSSET_STROKE, "60°"))
        .append(centeredText(109, 34, FONT_SMALL, GUSSET_STROKE, "20°"))
        .append(centeredText(171, 34, FONT_SMALL, GUSSET_STROKE, "20°"))
        .append(centeredText(140, 62, FONT_MED, ACCENT_BLUE, "Collar tie: " + collarMm + "mm"))
        .append(centeredText(72, 108, "5.5", MUTED_COLOR, "Inset " + lowerRunMm + "mm"))
        .append(
            centeredText(
                140,
                135,
                "8.2",
                INK_COLOR,
                String.format(
                    Locale.ROOT,
                    "%dx Gambrel Trusses | Low %dmm / Up %dmm",
                    pairs,
                    Math.round(calc.rafterCutLengthM() * 1000.0),
                    Math.round(calc.secondaryRafterLengthM() * 1000.0))))
        .append(
            centeredText(
                140,
                147,
                FONT_FOOTNOTE,
                MUTED_COLOR,
                "Gussets: " + (pairs * 6) + "x OSB/ply (6/truss, glue + min 6 fixings/leg)"))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  /**
   * Renders a two-panel SVG detail diagram of the Gambrel knuckle and peak gusset joints.
   *
   * <p>Draws the left panel illustrating the 60-to-20 degree knuckle joint (140-degree interior
   * angle, 20-degree mitre cut, collar tie, and gusset plate) and the right panel illustrating the
   * 20-degree peak plumb joint with eaves birdsmouth depth callouts from {@link BirdsmouthSpec}.
   *
   * @param params parsed shed parameters providing roof type label
   * @param calc computed calculation result providing {@link BirdsmouthSpec}
   * @return complete inline {@code <svg>} markup string for the Gambrel joint detail diagram
   */
  static String buildGambrelJointDetailSvg(ShedParameters params, ShedCalculationResult calc) {
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(
        SVG_OPEN
            + "<rect x='10' y='16' width='125' height='104' rx='4' fill='#f8fafc' stroke='#cbd5e1'/>"
            + "<rect x='145' y='16' width='125' height='104' rx='4' fill='#f8fafc'"
            + " stroke='#cbd5e1'/>");
    appendLine(svg, 30, 104, 62, 54, TIMBER_STROKE, "12");
    appendLine(svg, 62, 54, 122, 34, TIMBER_STROKE, "12");
    appendLine(svg, 62, 60, 124, 60, ACCENT_BLUE, "6");
    appendGussetBox(svg, 46, 39, 36, 30);
    svg.append(centeredText(72, 28, "7.0", INK_COLOR, "KNUCKLE JOINT (60°→20°)"))
        .append(centeredText(72, 83, "6.1", GUSSET_STROKE, "20.0° mitre cut on both ends"))
        .append(centeredText(72, 92, "5.9", MUTED_COLOR, "140° interior angle"))
        .append(centeredText(72, 111, FONT_SMALL, ACCENT_BLUE, "Collar tie spans across"));
    appendLine(svg, 158, 66, 208, 46, TIMBER_STROKE, "12");
    appendLine(svg, 258, 66, 208, 46, TIMBER_STROKE, "12");
    appendLine(svg, 208, 34, 208, 72, INK_COLOR, "1.0");
    appendGussetBox(svg, 184, 34, 48, 26);
    svg.append(centeredText(207, 28, "7.0", INK_COLOR, "PEAK JOINT (20°↔20°)"))
        .append(centeredText(207, 79, "6.1", GUSSET_STROKE, "20.0° plumb cut both rafters"))
        .append(
            centeredText(
                207,
                92,
                "5.9",
                MUTED_COLOR,
                "Eaves notch: " + bm.perpendicularDepthMm() + "mm deep"))
        .append(
            centeredText(
                207, 101, "5.8", MUTED_COLOR, "(max 1/3 = " + bm.maxAllowedDepthMm() + "mm)"))
        .append(
            centeredText(
                140,
                135,
                "8.2",
                INK_COLOR,
                params.roofType() + " | 12-18mm OSB/ply gussets on BOTH faces"))
        .append(
            centeredText(
                140,
                147,
                FONT_FOOTNOTE,
                MUTED_COLOR,
                "Apply D4 wood glue + min. 6 exterior screws/nails per rafter leg"))
        .append(SVG_CLOSE);
    return svg.toString();
  }

  /**
   * Renders a close-up SVG cross-section diagram of the rafter birdsmouth notch over double top
   * wall plates.
   *
   * <p>Clamps the visual pitch angle between 11 and 26 degrees for legible drafting, computes seat,
   * heel, tail, and ridge-end coordinates within the viewport, draws the stud and double top
   * plates, and delegates rafter polygon and dimension annotation rendering to {@link
   * #appendBirdsmouthNotchAndRafter} and {@link #appendBirdsmouthAnnotations}.
   *
   * @param params parsed shed parameters providing roof type label
   * @param calc computed calculation result providing {@link BirdsmouthSpec}
   * @return complete inline {@code <svg>} markup string for the birdsmouth detail diagram
   */
  static String buildBirdsmouthDetailSvg(ShedParameters params, ShedCalculationResult calc) {
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    double theta = Math.toRadians(Math.max(11.0, Math.min(26.0, bm.seatCutAngleDeg())));
    double tanT = Math.tan(theta);
    double cosT = Math.cos(theta);
    double seatPx =
        Math.min(
            48.0, Math.max(24.0, Math.min(BM_PLATE_W - 6.0, BM_MAX_THIRD_PX / Math.sin(theta))));
    double heelX = BM_PLATE_OUTER_X + seatPx;
    double plumbBottomY = BM_PLATE_TOP_Y + seatPx * tanT;
    double rafterVertPx = BM_RAFTER_DEPTH_PX / cosT;
    double thirdVertPx = BM_MAX_THIRD_PX / cosT;

    double tailX = Math.max(40.0, heelX - (122.0 - BM_PLATE_TOP_Y) / tanT);
    double ridgeEndX = Math.min(238.0, heelX + (BM_PLATE_TOP_Y - rafterVertPx - 24.0) / tanT);
    double tailBottomY = BM_PLATE_TOP_Y - (tailX - heelX) * tanT;
    double ridgeBottomY = BM_PLATE_TOP_Y - (ridgeEndX - heelX) * tanT;

    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(BIRDSMOUTH_SVG_OPEN)
        .append(
            "<rect x='108' y='114' width='54' height='8' fill='#f1e6d2' stroke='#8b6b4a'"
                + " stroke-width='1'/>"
                + "<rect x='108' y='86' width='54' height='14' fill='#e8d5b7' stroke='#5a3a1e'"
                + " stroke-width='1.5'/>"
                + "<rect x='108' y='100' width='54' height='14' fill='#e8d5b7' stroke='#5a3a1e'"
                + " stroke-width='1.5'/>")
        .append(centeredText(135, 109, FONT_SMALL, GUSSET_STROKE, "Top Plates"));

    appendBirdsmouthNotchAndRafter(
        svg,
        new BirdsmouthGeom(
            heelX,
            plumbBottomY,
            rafterVertPx,
            thirdVertPx,
            tailX,
            tailBottomY,
            ridgeEndX,
            ridgeBottomY,
            tanT));
    appendBirdsmouthAnnotations(svg, params, bm, tailX, heelX);
    return svg.append(SVG_CLOSE).toString();
  }

  /**
   * Appends the birdsmouth-notched rafter polygon, removed wedge highlight, and 1/3 depth limit
   * guide lines to the SVG builder.
   *
   * <p>Draws the shaded removed-notch reference triangle, the 7-vertex notched rafter body seating
   * onto the outer top plate corner, dashed original soffit and 1/3 max-depth limit lines, bold red
   * seat/heel cut lines, and a right-angle square indicator at the notch corner.
   *
   * @param svg mutable SVG string builder
   * @param g precomputed screen-space coordinates and slopes for the birdsmouth diagram
   */
  private static void appendBirdsmouthNotchAndRafter(StringBuilder svg, BirdsmouthGeom g) {
    double thirdStartX = Math.max(g.tailX() + 8.0, BM_PLATE_OUTER_X - 20.0);
    double thirdEndX = Math.min(g.ridgeEndX() - 8.0, g.heelX() + 26.0);
    double thirdStartY = BM_PLATE_TOP_Y - (thirdStartX - g.heelX()) * g.tanT() - g.thirdVertPx();
    double thirdEndY = BM_PLATE_TOP_Y - (thirdEndX - g.heelX()) * g.tanT() - g.thirdVertPx();

    // Removed-notch reference wedge + original uncut bottom line
    svg.append(
            String.format(
                Locale.ROOT,
                "<polygon points='%.1f,%.1f %.1f,%.1f %.1f,%.1f' fill='#fdecea'"
                    + " stroke='none'/>",
                BM_PLATE_OUTER_X,
                BM_PLATE_TOP_Y,
                g.heelX(),
                BM_PLATE_TOP_Y,
                BM_PLATE_OUTER_X,
                g.plumbBottomY()))
        // Actual 7-vertex notched rafter wrapping cleanly around the top plate corner
        .append(
            String.format(
                Locale.ROOT,
                "<polygon points='%.1f,%.1f %.1f,%.1f %.1f,%.1f %.1f,%.1f %.1f,%.1f %.1f,%.1f"
                    + " %.1f,%.1f' fill='#fdf6e7' stroke='#8b5a2b' stroke-width='2'"
                    + " stroke-linejoin='round'/>",
                g.tailX(),
                g.tailBottomY() - g.rafterVertPx(),
                g.ridgeEndX(),
                g.ridgeBottomY() - g.rafterVertPx(),
                g.ridgeEndX(),
                g.ridgeBottomY(),
                g.heelX(),
                BM_PLATE_TOP_Y,
                BM_PLATE_OUTER_X,
                BM_PLATE_TOP_Y,
                BM_PLATE_OUTER_X,
                g.plumbBottomY(),
                g.tailX(),
                g.tailBottomY()))
        .append(
            String.format(
                Locale.ROOT,
                RED_LINE_FMT
                    + " stroke-width='0.9' stroke-dasharray='2,2'/>"
                    + RED_LINE_FMT
                    + " stroke-width='1.0' stroke-dasharray='3,3'/>"
                    + RED_LINE_FMT
                    + " stroke-width='2.2'/>"
                    + RED_LINE_FMT
                    + " stroke-width='2.2'/>"
                    + "<path d='M%.1f %.1f h5 v5' fill='none' stroke='#c62828' stroke-width='0.8'/>",
                BM_PLATE_OUTER_X,
                g.plumbBottomY(),
                g.heelX(),
                BM_PLATE_TOP_Y,
                thirdStartX,
                thirdStartY,
                thirdEndX,
                thirdEndY,
                BM_PLATE_OUTER_X,
                BM_PLATE_TOP_Y,
                g.heelX(),
                BM_PLATE_TOP_Y,
                BM_PLATE_OUTER_X,
                BM_PLATE_TOP_Y,
                BM_PLATE_OUTER_X,
                g.plumbBottomY(),
                BM_PLATE_OUTER_X,
                BM_PLATE_TOP_Y + 0.0));
  }

  /**
   * Appends escaped seat/plumb cut labels, overhang dimension line, and summary text to the
   * birdsmouth SVG.
   *
   * <p>Calls {@code UnitFormatSupport.escapeSvgText} for degree and millimetre callouts, renders
   * the overhang horizontal dimension from {@code tailX} to {@link #BM_PLATE_OUTER_X}, and adds
   * header/footer annotations showing maximum 1/3 depth and notch count per rafter.
   *
   * @param svg mutable SVG string builder
   * @param params parsed shed parameters providing roof type label
   * @param bm calculated birdsmouth specification
   * @param tailX x-coordinate of the rafter eaves tail in SVG space
   * @param heelX x-coordinate of the birdsmouth heel corner in SVG space
   */
  private static void appendBirdsmouthAnnotations(
      StringBuilder svg, ShedParameters params, BirdsmouthSpec bm, double tailX, double heelX) {
    svg.append(
            String.format(
                Locale.ROOT,
                "<line x1='%.1f' y1='%.1f' x2='168' y2='93' stroke='#c62828' stroke-width='0.7'/>"
                    + "<text x='170' y='95' text-anchor='start' font-size='%s' fill='#c62828'>",
                heelX,
                BM_PLATE_TOP_Y,
                FONT_MED))
        .append(
            UnitFormatSupport.escapeSvgText(
                String.format(
                    Locale.ROOT, "Seat: %.1f° (%dmm)", bm.seatCutAngleDeg(), bm.seatCutLengthMm())))
        .append("</text><text x='170' y='106' text-anchor='start' font-size='")
        .append(FONT_MED)
        .append("' fill='#c62828'>")
        .append(
            UnitFormatSupport.escapeSvgText(
                String.format(
                    Locale.ROOT,
                    "Plumb: %.1f° (%dmm)",
                    bm.plumbCutAngleDeg(),
                    bm.plumbCutDepthMm())))
        .append(
            "</text><text x='170' y='117' text-anchor='start' font-size='5.8'"
                + " fill='#64748b'>Dashed = 1/3 max depth</text>");
    appendDimH(
        svg,
        (int) Math.round(tailX),
        (int) BM_PLATE_OUTER_X,
        132,
        9,
        "Overhang: " + bm.distanceFromEndMm() + "mm");
    svg.append(
            centeredText(
                140,
                14,
                "7.0",
                INK_COLOR,
                String.format(
                    Locale.ROOT,
                    "Birdsmouth Notch | Max 1/3 depth = %dmm",
                    bm.maxAllowedDepthMm())))
        .append(
            centeredText(
                140,
                156,
                "8.0",
                INK_COLOR,
                params.roofType()
                    + " | Depth "
                    + bm.perpendicularDepthMm()
                    + "mm / "
                    + bm.cutsPerRafter()
                    + " notch(es) per rafter"))
        .append(
            centeredText(
                140,
                168,
                "7.6",
                MUTED_COLOR,
                "Keep notch perpendicular depth <= 1/3 of rafter depth"));
  }

  private record BirdsmouthGeom(
      double heelX,
      double plumbBottomY,
      double rafterVertPx,
      double thirdVertPx,
      double tailX,
      double tailBottomY,
      double ridgeEndX,
      double ridgeBottomY,
      double tanT) {}

  /**
   * Renders a top-down SVG plan diagram showing roof truss spacing, ridge board, and diagonal wind
   * bracing.
   *
   * <p>Caps rendered truss lines at {@link #MAX_PLAN_TRUSSES} evenly spaced across the roof
   * outline, draws the central ridge board, adds blue dashed knuckle lines when the roof is a
   * Barn/Gambrel type, overlays red dashed diagonal wind bracing, and annotates roof length and
   * truss spacing.
   *
   * @param params parsed shed parameters providing roof type and stud/truss spacing
   * @param calc computed calculation result providing truss counts and overall roof length
   * @return complete inline {@code <svg>} markup string for the roof layout plan
   */
  static String buildRoofLayoutPlanSvg(ShedParameters params, ShedCalculationResult calc) {
    int pairs = Math.max(2, calc.rafterMemberCount() / 2);
    int drawCount = Math.min(MAX_PLAN_TRUSSES, pairs);
    String lower = params.roofType().toLowerCase(Locale.ROOT);
    boolean isGambrel = lower.contains("barn") || lower.contains("gambrel");

    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(
        SVG_OPEN
            + "<rect x='42' y='28' width='196' height='74' fill='#fdf6e7' stroke='#8b5a2b'"
            + " stroke-width='2'/>");
    for (int i = 0; i < drawCount; i++) {
      int x = 48 + i * 184 / (drawCount - 1);
      appendLine(svg, x, 28, x, 102, TIMBER_STROKE, "1.8");
    }
    appendLine(svg, 42, 65, 238, 65, INK_COLOR, "2.6");
    if (isGambrel) {
      svg.append("<line x1='42' y1='42' x2='238' y2='42' stroke='")
          .append(ACCENT_BLUE)
          .append(
              "' stroke-width='1.2' stroke-dasharray='4,2'/>"
                  + "<line x1='42' y1='88' x2='238' y2='88' stroke='")
          .append(ACCENT_BLUE)
          .append("' stroke-width='1.2' stroke-dasharray='4,2'/>");
    }
    svg.append(
        "<line x1='48' y1='32' x2='140' y2='98' stroke='#c62828' stroke-width='1.1"
            + DASH_4_3
            + "<line x1='140' y1='32' x2='232' y2='98' stroke='#c62828' stroke-width='1.1"
            + DASH_4_3);
    appendDimH(
        svg, 42, 238, 18, -4, "Roof L: " + UnitFormatSupport.formatDualMeters(calc.roofLengthM()));
    appendDimH(
        svg,
        42,
        238,
        112,
        9,
        pairs + " trusses @ " + params.studSpacingMm() + "mm centres | 300mm overhangs");
    svg.append(
            centeredText(
                140,
                135,
                "8.2",
                INK_COLOR,
                isGambrel
                    ? "Ridge board + knuckle lines (blue) + wind bracing (red)"
                    : "Ridge board + gable overhangs + diagonal wind bracing (red)"))
        .append(
            centeredText(
                140,
                147,
                FONT_FOOTNOTE,
                MUTED_COLOR,
                "Fit end gable trusses first, pull string line, then add hurricane clips"))
        .append(SVG_CLOSE);
    return svg.toString();
  }
}
