package com.shedplanner.service.service;

import com.shedplanner.service.service.RoofPlanCalculator.RoofCalc;
import com.shedplanner.service.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.service.service.ShedCalculationResult.WallHeightSpec;
import com.shedplanner.service.service.UkSpanTables.TimberSection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Computes wall framing stud sizing, heights, timber stock plans, and sheathing/cladding areas. */
final class WallPlanCalculator {

  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double FEATHER_BOARD_WASTE_FACTOR = 1.15;
  private static final double DOOR_OPENING_AREA_M2 = 0.85 * 1.90;
  private static final int DOOR_ROUGH_HEIGHT_MM = 1900;
  private static final int DOOR_ROUGH_WIDTH_MM = 850;
  private static final double MEMBRANE_ROLL_AREA_M2 = 37.5;
  private static final double CLADDING_NAILS_M2_PER_PACK = 25.0;

  private WallPlanCalculator() {}

  static WallCalc computeWalls(
      ShedParameters params,
      double width,
      double length,
      double height,
      int spacingMm,
      double spacingM,
      RoofCalc roof) {
    TimberSection studSection = UkSpanTables.selectWallStud(width, length, height, spacingMm);
    int lengthWallStuds = (int) Math.ceil(length / spacingM) + 1;
    int widthWallStuds = (int) Math.ceil(width / spacingM) + 1;
    int studCount = 2 * lengthWallStuds + 2 + 2 * widthWallStuds;

    WallHeightSpec heightSpec = computeWallHeightSpec(height, studSection, roof, widthWallStuds);
    TimberFramePlan wallTimberPlan =
        computeWallTimberPlan(
            studSection,
            width,
            length,
            spacingMm,
            spacingM,
            lengthWallStuds,
            widthWallStuds,
            roof,
            heightSpec);

    double perimeter = 2.0 * (width + length);
    double grossWallArea = perimeter * height + roof.gableExtraAreaM2();
    double netWallArea = Math.max(1.0, grossWallArea - DOOR_OPENING_AREA_M2);
    int osb9Sheets =
        Math.max(1, (int) Math.ceil(netWallArea * STANDARD_WASTE_FACTOR / OSB_SHEET_AREA_M2));

    String lowerCladding = params.cladding().toLowerCase(Locale.ROOT);
    double claddingWaste =
        lowerCladding.contains("feather") ? FEATHER_BOARD_WASTE_FACTOR : STANDARD_WASTE_FACTOR;
    int claddingAreaM2 = (int) Math.ceil(netWallArea * claddingWaste);
    int membraneRolls =
        Math.max(1, (int) Math.ceil(netWallArea * STANDARD_WASTE_FACTOR / MEMBRANE_ROLL_AREA_M2));
    int nailPacks = Math.max(1, (int) Math.ceil(claddingAreaM2 / CLADDING_NAILS_M2_PER_PACK));

    return new WallCalc(
        studSection,
        studCount,
        wallTimberPlan,
        heightSpec,
        netWallArea,
        osb9Sheets,
        claddingAreaM2,
        membraneRolls,
        nailPacks);
  }

  private static WallHeightSpec computeWallHeightSpec(
      double height, TimberSection studSection, RoofCalc roof, int widthWallStuds) {
    int plateDeductionMm = 3 * studSection.thicknessMm();
    int lowWallHeightMm = (int) Math.round(height * 1000.0);
    int highWallHeightMm =
        roof.isMonoPitch() ? (int) Math.round((height + roof.riseM()) * 1000.0) : lowWallHeightMm;
    int lowStudCutMm = Math.max(100, lowWallHeightMm - plateDeductionMm);
    int highStudCutMm = Math.max(100, highWallHeightMm - plateDeductionMm);
    int stepPerBayMm =
        roof.isMonoPitch() && widthWallStuds > 1
            ? (int) Math.round((highStudCutMm - lowStudCutMm) / (double) (widthWallStuds - 1))
            : 0;
    return new WallHeightSpec(
        roof.isMonoPitch(),
        lowWallHeightMm,
        highWallHeightMm,
        lowStudCutMm,
        highStudCutMm,
        stepPerBayMm);
  }

  private static TimberFramePlan computeWallTimberPlan(
      TimberSection studSection,
      double width,
      double length,
      int spacingMm,
      double spacingM,
      int lengthWallStuds,
      int widthWallStuds,
      RoofCalc roof,
      WallHeightSpec heightSpec) {
    List<Integer> cuts = new ArrayList<>();
    int endInnerWidth = Math.max(100, (int) Math.round(width * 1000.0) - 2 * studSection.depthMm());
    List<Integer> longPlate = StockRunSplitter.splitRunToStock((int) Math.round(length * 1000.0));
    for (int i = 0; i < 6; i++) {
      cuts.addAll(longPlate);
    }
    if (roof.isMonoPitch()) {
      addMonoPitchWallCuts(cuts, endInnerWidth, lengthWallStuds, widthWallStuds, roof, heightSpec);
    } else {
      addUniformWallCuts(cuts, endInnerWidth, lengthWallStuds, widthWallStuds, heightSpec);
    }
    int jackLen = Math.min(DOOR_ROUGH_HEIGHT_MM, heightSpec.lowStudCutMm());
    cuts.add(jackLen);
    cuts.add(jackLen);
    cuts.add(DOOR_ROUGH_WIDTH_MM + 2 * studSection.thicknessMm());

    double perimeter = 2.0 * (width + length);
    int wallNoggins = Math.max(4, (int) Math.ceil(perimeter / spacingM) - 2);
    int nogginLen = Math.max(100, spacingMm - studSection.thicknessMm());
    return TimberStockOptimizer.optimizeTimber(
        studSection.displayLabel(), cuts, wallNoggins, nogginLen);
  }

  private static void addMonoPitchWallCuts(
      List<Integer> cuts,
      int endInnerWidth,
      int lengthWallStuds,
      int widthWallStuds,
      RoofCalc roof,
      WallHeightSpec heightSpec) {
    List<Integer> levelEndPlate = StockRunSplitter.splitRunToStock(endInnerWidth);
    cuts.addAll(levelEndPlate);
    cuts.addAll(levelEndPlate);
    int rakedPlateMm =
        (int) Math.round(endInnerWidth / Math.cos(Math.toRadians(roof.pitchDegrees())));
    List<Integer> rakedEndPlate = StockRunSplitter.splitRunToStock(rakedPlateMm);
    for (int i = 0; i < 4; i++) {
      cuts.addAll(rakedEndPlate);
    }
    for (int i = 0; i < lengthWallStuds; i++) {
      cuts.add(heightSpec.highStudCutMm());
      cuts.add(heightSpec.lowStudCutMm());
    }
    int studDelta = heightSpec.highStudCutMm() - heightSpec.lowStudCutMm();
    for (int end = 0; end < 2; end++) {
      for (int i = 0; i < widthWallStuds; i++) {
        double ratio = widthWallStuds > 1 ? i / (double) (widthWallStuds - 1) : 0.0;
        cuts.add((int) Math.round(heightSpec.highStudCutMm() - ratio * studDelta));
      }
    }
  }

  private static void addUniformWallCuts(
      List<Integer> cuts,
      int endInnerWidth,
      int lengthWallStuds,
      int widthWallStuds,
      WallHeightSpec heightSpec) {
    List<Integer> endPlate = StockRunSplitter.splitRunToStock(endInnerWidth);
    for (int i = 0; i < 6; i++) {
      cuts.addAll(endPlate);
    }
    int totalMainStuds = 2 * lengthWallStuds + 2 * widthWallStuds;
    for (int i = 0; i < totalMainStuds; i++) {
      cuts.add(heightSpec.lowStudCutMm());
    }
  }

  record WallCalc(
      TimberSection studSection,
      int studCount,
      TimberFramePlan timberPlan,
      WallHeightSpec heightSpec,
      double netWallAreaM2,
      int osb9Sheets,
      int claddingAreaM2,
      int membraneRolls,
      int claddingNailPacks) {}
}
