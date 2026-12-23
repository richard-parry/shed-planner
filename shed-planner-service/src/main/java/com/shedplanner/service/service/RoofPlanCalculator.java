package com.shedplanner.service.service;

import com.shedplanner.service.service.UkSpanTables.TimberSection;
import java.util.Locale;

/** Roof framing, sheathing, and covering calculator using UK C24 span tables. */
final class RoofPlanCalculator {

  private static final double ROOF_OVERHANG_M = 0.15;
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double FELT_ROLL_COVERAGE_M2 = 8.5;
  private static final double EPDM_WASTE_FACTOR = 1.15;
  private static final double METAL_ROOF_WASTE_FACTOR = 1.12;
  private static final double SHINGLE_PACK_COVERAGE_M2 = 3.0;
  private static final double LIQUID_TIN_COVERAGE_M2 = 5.0;

  private static final double FLAT_PITCH_DEG = 10.0;
  private static final double APEX_PITCH_DEG = 22.5;
  private static final double GAMBREL_LOWER_PITCH_DEG = 60.0;
  private static final double GAMBREL_UPPER_PITCH_DEG = 20.0;
  private static final double GAMBREL_LOWER_RUN_RATIO = 0.25;
  private static final double GAMBREL_UPPER_RUN_RATIO = 0.75;

  private RoofPlanCalculator() {}

  static RoofCalc computeRoof(
      ShedParameters params, double width, double length, int spacingMm, double spacingM) {
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    double roofLength = length + 2.0 * ROOF_OVERHANG_M;
    int rafterBays = (int) Math.ceil(roofLength / spacingM) + 1;

    RoofCalc geometry;
    if (lowerRoof.contains("pent") || lowerRoof.contains("lean")) {
      geometry = computeMonoPitchRoof(width, roofLength, spacingMm, rafterBays);
    } else if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      geometry = computeGambrelRoof(width, roofLength, spacingMm, rafterBays);
    } else {
      geometry = computeApexRoof(width, roofLength, spacingMm, rafterBays);
    }

    String coveringKey = resolveRoofCoveringKey(params.roofingMaterial());
    int coveringQty = computeRoofCoveringQuantity(coveringKey, geometry.roofAreaM2());
    int osb18RoofSheets =
        Math.max(
            1, (int) Math.ceil(geometry.roofAreaM2() * STANDARD_WASTE_FACTOR / OSB_SHEET_AREA_M2));

    return new RoofCalc(
        geometry.pitchDegrees(),
        geometry.riseM(),
        geometry.clearSpanM(),
        geometry.roofAreaM2(),
        geometry.gableExtraAreaM2(),
        geometry.rafterSection(),
        geometry.rafterMemberCount(),
        geometry.timberLinearMeters(),
        geometry.requiresPurlin(),
        osb18RoofSheets,
        coveringKey,
        coveringQty);
  }

  private static RoofCalc computeMonoPitchRoof(
      double width, double roofLength, int spacingMm, int rafterCount) {
    double rise = width * Math.tan(Math.toRadians(FLAT_PITCH_DEG));
    double slopeLength = Math.hypot(width, rise) + 2.0 * ROOF_OVERHANG_M;
    double roofArea = slopeLength * roofLength;
    TimberSection section = UkSpanTables.selectFlatRoofJoist(width, spacingMm);
    boolean purlin = UkSpanTables.exceedsFlatRoofSingleSpan(width, spacingMm);
    int linearM = (int) Math.ceil(rafterCount * UkSpanTables.roundToStockLength(slopeLength));
    double gableArea = width * rise;
    return new RoofCalc(
        FLAT_PITCH_DEG,
        rise,
        width,
        roofArea,
        gableArea,
        section,
        rafterCount,
        linearM,
        purlin,
        0,
        "",
        0);
  }

  private static RoofCalc computeApexRoof(
      double width, double roofLength, int spacingMm, int rafterPairs) {
    double halfWidth = width / 2.0;
    double rise = halfWidth * Math.tan(Math.toRadians(APEX_PITCH_DEG));
    double clearSpan = Math.hypot(halfWidth, rise);
    double eachSlope = clearSpan + ROOF_OVERHANG_M;
    double roofArea = 2.0 * eachSlope * roofLength;
    TimberSection section = UkSpanTables.selectPitchedRoofRafter(clearSpan, spacingMm);
    boolean purlin = UkSpanTables.exceedsPitchedRoofSingleSpan(clearSpan, spacingMm);
    double totalTimber =
        2.0 * rafterPairs * UkSpanTables.roundToStockLength(eachSlope)
            + UkSpanTables.roundToStockLength(roofLength)
            + rafterPairs * 0.5 * UkSpanTables.roundToStockLength(width);
    return new RoofCalc(
        APEX_PITCH_DEG,
        rise,
        clearSpan,
        roofArea,
        width * rise,
        section,
        rafterPairs * 2,
        (int) Math.ceil(totalTimber),
        purlin,
        0,
        "",
        0);
  }

  private static RoofCalc computeGambrelRoof(
      double width, double roofLength, int spacingMm, int rafterPairs) {
    double halfWidth = width / 2.0;
    double lowerRun = halfWidth * GAMBREL_LOWER_RUN_RATIO;
    double upperRun = halfWidth * GAMBREL_UPPER_RUN_RATIO;
    double lowerRise = lowerRun * Math.tan(Math.toRadians(GAMBREL_LOWER_PITCH_DEG));
    double upperRise = upperRun * Math.tan(Math.toRadians(GAMBREL_UPPER_PITCH_DEG));
    double lowerSlope = Math.hypot(lowerRun, lowerRise);
    double upperSlope = Math.hypot(upperRun, upperRise);
    double clearSpan = Math.max(lowerSlope, upperSlope);
    double sideSlope = lowerSlope + upperSlope + ROOF_OVERHANG_M;
    double roofArea = 2.0 * sideSlope * roofLength;
    TimberSection section = UkSpanTables.selectPitchedRoofRafter(clearSpan, spacingMm);
    boolean purlin = UkSpanTables.exceedsPitchedRoofSingleSpan(clearSpan, spacingMm);
    double totalTimber =
        2.0 * rafterPairs * UkSpanTables.roundToStockLength(sideSlope)
            + UkSpanTables.roundToStockLength(roofLength)
            + rafterPairs * 0.5 * UkSpanTables.roundToStockLength(width);
    double gableArea = 2.0 * (lowerRun * lowerRise + upperRun * (2.0 * lowerRise + upperRise));
    return new RoofCalc(
        GAMBREL_LOWER_PITCH_DEG,
        lowerRise + upperRise,
        clearSpan,
        roofArea,
        gableArea,
        section,
        rafterPairs * 2,
        (int) Math.ceil(totalTimber),
        purlin,
        0,
        "",
        0);
  }

  private static String resolveRoofCoveringKey(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("epdm")) {
      return "roofing_epdm";
    }
    if (lower.contains("metal")) {
      return "roofing_metal";
    }
    if (lower.contains("shingle")) {
      return "roofing_felt_shingles";
    }
    if (lower.contains("liquid")) {
      return "roofing_liquid";
    }
    return "roofing_felt";
  }

  private static int computeRoofCoveringQuantity(String coveringKey, double roofAreaM2) {
    return switch (coveringKey) {
      case "roofing_epdm" -> (int) Math.ceil(roofAreaM2 * EPDM_WASTE_FACTOR);
      case "roofing_metal" -> (int) Math.ceil(roofAreaM2 * METAL_ROOF_WASTE_FACTOR);
      case "roofing_felt_shingles" ->
          Math.max(
              1, (int) Math.ceil(roofAreaM2 * STANDARD_WASTE_FACTOR / SHINGLE_PACK_COVERAGE_M2));
      case "roofing_liquid" ->
          Math.max(1, (int) Math.ceil(roofAreaM2 * STANDARD_WASTE_FACTOR / LIQUID_TIN_COVERAGE_M2));
      default -> Math.max(1, (int) Math.ceil(roofAreaM2 / FELT_ROLL_COVERAGE_M2));
    };
  }

  record RoofCalc(
      double pitchDegrees,
      double riseM,
      double clearSpanM,
      double roofAreaM2,
      double gableExtraAreaM2,
      TimberSection rafterSection,
      int rafterMemberCount,
      int timberLinearMeters,
      boolean requiresPurlin,
      int osb18Sheets,
      String coveringKey,
      int coveringQuantity) {}
}
