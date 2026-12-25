package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.StructuralCheckDto;
import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.QuickJackSpec;
import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Produces practical DIY structural screening checks from BS 5268-7 / TRADA C24 span tables. */
final class StructuralScreeningEvaluator {

  private static final String STATUS_PASS = "PASS";
  private static final String STATUS_ADVISORY = "ADVISORY";
  private static final int ADVISORY_UTILIZATION_PERCENT = 90;
  private static final int STUD_2X2_DEPTH_MM = 47;
  private static final int STUD_2X3_DEPTH_MM = 75;
  private static final int STANDARD_SPACING_MM = 400;
  private static final double STUD_2X4_MAX_HEIGHT_M = 3.0;
  private static final double HEADER_2X2_MAX_SPAN_M = 1.00;
  private static final double HEADER_2X3_MAX_SPAN_M = 1.35;
  private static final double HEADER_2X4_MAX_SPAN_M = 1.80;
  private static final double SPAN_EPSILON = 1e-6;
  private static final double MAX_BEARER_SPACING_M = 1.50;

  private StructuralScreeningEvaluator() {}

  static double maxWallStudHeight(TimberSection section, int spacingMm) {
    UkSpanTableData.StudLimits limits = UkSpanTables.current().studLimits();
    if (section.depthMm() <= STUD_2X2_DEPTH_MM) {
      return limits.smallStandard().maxHeight();
    }
    if (section.depthMm() <= STUD_2X3_DEPTH_MM) {
      return spacingMm <= STANDARD_SPACING_MM
          ? limits.mediumStandard().maxHeight()
          : limits.mediumWide().maxHeight();
    }
    return STUD_2X4_MAX_HEIGHT_M;
  }

  static double maxDoorHeaderSpan(TimberSection wallStudSection) {
    if (wallStudSection.depthMm() <= STUD_2X2_DEPTH_MM) {
      return HEADER_2X2_MAX_SPAN_M;
    }
    if (wallStudSection.depthMm() <= STUD_2X3_DEPTH_MM) {
      return HEADER_2X3_MAX_SPAN_M;
    }
    return HEADER_2X4_MAX_SPAN_M;
  }

  static List<StructuralCheckDto> evaluate(ShedParameters params, ShedCalculationResult calc) {
    List<StructuralCheckDto> checks = new ArrayList<>();
    checks.add(checkFloorJoists(params, calc));
    checks.add(checkWallStuds(params, calc));
    checks.add(checkRoofMembers(params, calc));
    checks.add(checkDoorHeader(params, calc));
    if (!params.isSolidBase()) {
      checks.add(checkBaseSupports(params, calc));
    }
    return List.copyOf(checks);
  }

  private static StructuralCheckDto checkFloorJoists(
      ShedParameters params, ShedCalculationResult calc) {
    TimberSection section = calc.selectedFloorOption().section();
    int spacingMm = params.studSpacingMm();
    double maxSpan = round2(section.maxSpanForSpacing(spacingMm));
    if (params.isSolidBase()) {
      return new StructuralCheckDto(
          "Floor Joists",
          section.displayLabel(),
          spacingMm,
          0.0,
          maxSpan,
          0,
          STATUS_PASS,
          String.format(
              Locale.ROOT,
              "Continuously supported on %s (single-span C24 rating up to %.2fm at %dmm centres).",
              params.baseMaterial(),
              maxSpan,
              spacingMm));
    }
    double clearSpan = round2(calc.selectedFloorOption().clearSpanM());
    int util = calcUtilization(clearSpan, maxSpan);
    String status =
        clearSpan > maxSpan + SPAN_EPSILON || util >= ADVISORY_UTILIZATION_PERCENT
            ? STATUS_ADVISORY
            : STATUS_PASS;
    String notes =
        STATUS_ADVISORY.equals(status)
            ? String.format(
                Locale.ROOT,
                "Near or exceeding %.2fm C24 limit; consider deeper joists or adding a bearer row.",
                maxSpan)
            : String.format(
                Locale.ROOT,
                "Clear span across %d bearer rows satisfies BS 5268-7 / TRADA C24 limit.",
                calc.activeBearerRows());
    return new StructuralCheckDto(
        "Floor Joists", section.displayLabel(), spacingMm, clearSpan, maxSpan, util, status, notes);
  }

  private static StructuralCheckDto checkWallStuds(
      ShedParameters params, ShedCalculationResult calc) {
    TimberSection section = calc.wallStudSection();
    int spacingMm = params.studSpacingMm();
    double maxHeight = round2(maxWallStudHeight(section, spacingMm));
    double actualHeight = round2(calc.wallHeightSpec().highWallHeightMm() / 1000.0);
    int util = calcUtilization(actualHeight, maxHeight);
    String status =
        actualHeight > maxHeight + SPAN_EPSILON || util >= ADVISORY_UTILIZATION_PERCENT
            ? STATUS_ADVISORY
            : STATUS_PASS;
    String wallType = calc.wallHeightSpec().monoPitch() ? "tall mono-pitch wall" : "eaves wall";
    String notes =
        STATUS_ADVISORY.equals(status)
            ? String.format(
                Locale.ROOT,
                "%.2fm %s approaches or exceeds %.2fm screening height; step up stud depth or keep"
                    + " mid-height noggins tight.",
                actualHeight,
                wallType,
                maxHeight)
            : String.format(
                Locale.ROOT,
                "%.2fm %s height screened with mid-height noggins and 9mm OSB3 racking sheathing.",
                actualHeight,
                wallType);
    return new StructuralCheckDto(
        "Wall Studs",
        section.displayLabel(),
        spacingMm,
        actualHeight,
        maxHeight,
        util,
        status,
        notes);
  }

  private static StructuralCheckDto checkRoofMembers(
      ShedParameters params, ShedCalculationResult calc) {
    TimberSection section = calc.rafterSection();
    int spacingMm = params.studSpacingMm();
    double maxSpan = round2(section.maxSpanForSpacing(spacingMm));
    double clearSpan = round2(calc.roofClearSpanM());
    int util = calcUtilization(clearSpan, maxSpan);
    boolean advisory =
        calc.requiresIntermediatePurlin()
            || clearSpan > maxSpan + SPAN_EPSILON
            || util >= ADVISORY_UTILIZATION_PERCENT;
    String status = advisory ? STATUS_ADVISORY : STATUS_PASS;
    String member =
        params.isFlatRoof()
            ? "Flat Roof Joists"
            : calc.wallHeightSpec().monoPitch() ? "Mono-Pitch Rafters" : "Roof Rafters";
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    String notes =
        calc.requiresIntermediatePurlin()
            ? String.format(
                Locale.ROOT,
                "Exceeds %.2fm single-span C24 limit; install an intermediate purlin or central"
                    + " support beam.",
                maxSpan)
            : String.format(
                Locale.ROOT,
                "Within BS 5268-7 / TRADA C24 span limit. Birdsmouth notch: %dmm deep (max %dmm).",
                bm.perpendicularDepthMm(),
                bm.maxAllowedDepthMm());
    return new StructuralCheckDto(
        member, section.displayLabel(), spacingMm, clearSpan, maxSpan, util, status, notes);
  }

  private static StructuralCheckDto checkDoorHeader(
      ShedParameters params, ShedCalculationResult calc) {
    TimberSection section = calc.wallStudSection();
    int spacingMm = params.studSpacingMm();
    double maxSpan = round2(maxDoorHeaderSpan(section));
    double openingSpan = round2(WallPlanCalculator.doorRoughWidthMm(params) / 1000.0);
    int util = calcUtilization(openingSpan, maxSpan);
    boolean advisory = openingSpan > maxSpan + SPAN_EPSILON || util >= ADVISORY_UTILIZATION_PERCENT;
    String status = advisory ? STATUS_ADVISORY : STATUS_PASS;
    String sectionLabel = (params.isDoubleDoor() ? "2x " : "Doubled ") + section.displayLabel();
    String doorLabel = params.isDoubleDoor() ? "double doorway" : "single doorway";
    String notes =
        advisory
            ? String.format(
                Locale.ROOT,
                "%.2fm %s nears or exceeds %.2fm limit for %s lintel; consider a doubled"
                    + " 47x100mm (2x4) C24 header on edge.",
                openingSpan,
                doorLabel,
                maxSpan,
                section.imperialLabel())
            : String.format(
                Locale.ROOT,
                "Doubled header supported on jack studs spans %.2fm %s.",
                openingSpan,
                doorLabel);
    return new StructuralCheckDto(
        "Door Header / Lintel", sectionLabel, spacingMm, openingSpan, maxSpan, util, status, notes);
  }

  private static StructuralCheckDto checkBaseSupports(
      ShedParameters params, ShedCalculationResult calc) {
    int spacingMm = params.studSpacingMm();
    if (params.usesQuickJack() && calc.quickJackSpec() != null) {
      QuickJackSpec spec = calc.quickJackSpec();
      double bearerSpan = round2(params.lengthMeters() / Math.max(1, spec.cols() - 1));
      int spanUtil = calcUtilization(bearerSpan, MAX_BEARER_SPACING_M);
      int loadUtil =
          spec.maxLoadPerJackKg() > 0
              ? (int) Math.round(spec.loadPerJackKg() * 100.0 / spec.maxLoadPerJackKg())
              : 0;
      int util = Math.max(spanUtil, loadUtil);
      boolean advisory = spec.exceedsPlateCapacity() || util >= ADVISORY_UTILIZATION_PERCENT;
      String status = advisory ? STATUS_ADVISORY : STATUS_PASS;
      String notes =
          spec.exceedsPlateCapacity()
              ? String.format(
                  Locale.ROOT,
                  "Est. %.0f kg/jack exceeds %d kg plate rating; add jacks or choose More Ground"
                      + " Supports.",
                  spec.loadPerJackKg(),
                  spec.maxLoadPerJackKg())
              : String.format(
                  Locale.ROOT,
                  "Est. %.0f kg/jack vs %d kg plate rating across %d QuickJack units.",
                  spec.loadPerJackKg(),
                  spec.maxLoadPerJackKg(),
                  spec.totalJacks());
      return new StructuralCheckDto(
          "QuickJack Base Plates",
          spec.basePlateLabel(),
          spacingMm,
          bearerSpan,
          MAX_BEARER_SPACING_M,
          util,
          status,
          notes);
    }
    double bearerSpan = round2(params.lengthMeters() / Math.max(1, calc.supportsPerBearer() - 1));
    int util = calcUtilization(bearerSpan, MAX_BEARER_SPACING_M);
    boolean advisory =
        bearerSpan > MAX_BEARER_SPACING_M + SPAN_EPSILON || util >= ADVISORY_UTILIZATION_PERCENT;
    String status = advisory ? STATUS_ADVISORY : STATUS_PASS;
    String notes =
        String.format(
            Locale.ROOT,
            "%d supports per bearer row (%d total) along %.2fm length.",
            calc.supportsPerBearer(),
            calc.activeGroundSupports(),
            params.lengthMeters());
    return new StructuralCheckDto(
        "Bearer Beams",
        "100x100mm Treated Timber",
        spacingMm,
        bearerSpan,
        MAX_BEARER_SPACING_M,
        util,
        status,
        notes);
  }

  private static int calcUtilization(double actual, double max) {
    if (max <= SPAN_EPSILON) {
      return 0;
    }
    return (int) Math.round(actual * 100.0 / max);
  }

  private static double round2(double value) {
    return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).doubleValue();
  }
}
