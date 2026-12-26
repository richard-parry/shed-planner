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
  private static final String SVG_CLOSE = "</svg>";
  private static final String DASH_4_3 = "' stroke-dasharray='4,3'/>";

  private RoofTrussDiagramBuilder() {}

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

  static String buildBirdsmouthDetailSvg(ShedParameters params, ShedCalculationResult calc) {
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    StringBuilder svg = new StringBuilder(SVG_CAPACITY);
    svg.append(
            SVG_OPEN
                + "<rect x='118' y='74' width='52' height='18' fill='#e8d5b7' stroke='#5a3a1e'"
                + " stroke-width='1.5'/><rect x='118' y='92' width='52' height='18'"
                + " fill='#e8d5b7' stroke='#5a3a1e' stroke-width='1.5'/>")
        .append(centeredText(144, 104, FONT_SMALL, GUSSET_STROKE, "Top Plates"))
        .append(
            "<polygon points='38,94 238,24 248,50 48,120' fill='#fdf6e7' stroke='#8b5a2b'"
                + " stroke-width='2'/><polygon points='118,74 166,74 118,62' fill='#fdecea'"
                + " stroke='#c62828' stroke-width='1.2'/><line x1='96' y1='64' x2='196' y2='29'"
                + " stroke='#c62828' stroke-width='1.0' stroke-dasharray='3,3'/>");
    appendDimH(svg, 44, 118, 124, 8, "Overhang: " + bm.distanceFromEndMm() + "mm");
    svg.append(
            centeredText(
                144,
                18,
                "7.0",
                INK_COLOR,
                String.format(
                    Locale.ROOT,
                    "Birdsmouth Notch | Max 1/3 depth = %dmm",
                    bm.maxAllowedDepthMm())))
        .append(
            centeredText(
                194,
                74,
                FONT_MED,
                "#c62828",
                String.format(
                    Locale.ROOT, "Seat: %.1f° (%dmm)", bm.seatCutAngleDeg(), bm.seatCutLengthMm())))
        .append(
            centeredText(
                194,
                84,
                FONT_MED,
                "#c62828",
                String.format(
                    Locale.ROOT,
                    "Plumb: %.1f° (%dmm)",
                    bm.plumbCutAngleDeg(),
                    bm.plumbCutDepthMm())))
        .append(
            centeredText(
                140,
                137,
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
                148,
                "7.6",
                MUTED_COLOR,
                "Keep notch perpendicular depth <= 1/3 of rafter depth"))
        .append(SVG_CLOSE);
    return svg.toString();
  }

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
