package com.shedplanner.planner.service;

import com.shedplanner.planner.service.RoofPlanCalculator.RoofCalc;
import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.FloorSupportOption;
import com.shedplanner.planner.service.ShedCalculationResult.QuickJackSpec;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import com.shedplanner.planner.service.WallPlanCalculator.WallCalc;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Pure engineering calculator producing material quantities, stock plans, and cut geometry. */
public final class ShedPlanCalculator {

  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double FLOORING_BOARD_AREA_M2 = 2.40 * 0.60;
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double MAX_BEARER_SUPPORT_SPACING_M = 1.5;
  private static final double SCREWS_M2_PER_BOX = 25.0;
  private static final double TWO_ROW_NOGGIN_WIDTH_M = 2.4;

  private ShedPlanCalculator() {}

  public static ShedCalculationResult calculate(ShedParameters params) {
    double width = params.widthMeters();
    double length = params.lengthMeters();
    double height = params.heightMeters();
    int spacingMm = params.studSpacingMm();
    double spacingM = spacingMm / 1000.0;
    double floorArea = width * length;

    int supportsPerBearer = Math.max(2, (int) Math.ceil(length / MAX_BEARER_SUPPORT_SPACING_M) + 1);
    FloorSupportOption deeperOption =
        computeDeeperTimberOption(width, spacingMm, supportsPerBearer);
    FloorSupportOption moreSupportsOption =
        computeMoreSupportsOption(width, spacingMm, supportsPerBearer, deeperOption.bearerRows());

    FloorSupportOption selectedFloor = selectFloorOption(params, deeperOption, moreSupportsOption);
    int activeSupports = params.isSolidBase() ? 0 : selectedFloor.totalSupports();
    int activeBearerRows = params.isSolidBase() ? 0 : selectedFloor.bearerRows();
    TimberFramePlan bearerTimberPlan =
        computeBearerTimberPlan(params.usesQuickJack() ? 0 : activeBearerRows, length);

    int floorJoistCount = (int) Math.ceil(length / spacingM) + 1;
    TimberFramePlan floorTimberPlan =
        computeFloorTimberPlan(selectedFloor.section(), floorJoistCount, width, length, spacingMm);
    int joistHangers = floorJoistCount * 2;

    int osb18FloorSheets = ceilSheets(floorArea, OSB_SHEET_AREA_M2);
    int flooring22Boards = ceilSheets(floorArea, FLOORING_BOARD_AREA_M2);
    SheetMaterialPlan floorDeckPlan =
        SheetMaterialCalculator.buildFloorDeckPlan(
            params, width, length, osb18FloorSheets, flooring22Boards);

    RoofCalc roof = RoofPlanCalculator.computeRoof(params, width, length, spacingMm, spacingM);
    WallCalc wall =
        WallPlanCalculator.computeWalls(params, width, length, height, spacingMm, spacingM, roof);
    BirdsmouthSpec birdsmouthSpec =
        RoofPlanCalculator.computeBirdsmouth(
            roof.pitchDegrees(),
            roof.rafterSection().depthMm(),
            wall.studSection().depthMm(),
            roof.overhangAlongSlopeMm(),
            roof.isMonoPitch());
    TimberFramePlan roofTimberPlan = computeRoofTimberPlan(params, roof, width, spacingMm);

    SheetMaterialPlan wallSheathingPlan =
        SheetMaterialCalculator.buildWallSheathingPlan(
            wall.netWallAreaM2(), wall.osb9Sheets(), wall.heightSpec());
    SheetMaterialPlan roofSheathingPlan =
        SheetMaterialCalculator.buildRoofSheathingPlan(roof, roof.osb18Sheets());

    int totalScrewsBoxes =
        Math.max(
            2,
            (int)
                Math.ceil(
                    (floorArea + wall.netWallAreaM2() + roof.roofAreaM2()) / SCREWS_M2_PER_BOX));

    QuickJackSpec quickJackSpec =
        params.usesQuickJack()
            ? QuickJackPlanCalculator.calculate(
                params,
                floorArea,
                wall.netWallAreaM2(),
                roof.roofAreaM2(),
                activeBearerRows,
                supportsPerBearer)
            : null;

    ShedInsulationSpec ins = params.insulationSpec();
    double insulatedArea = ins.insulatedAreaM2(wall.netWallAreaM2(), roof.roofAreaM2(), floorArea);
    int pirBoards = ins.pirBoardCount(insulatedArea);
    int vclRolls = ins.vclRollCount(insulatedArea);
    int foilTapeRolls = ins.foilTapeRolls(pirBoards);
    double liningArea = ins.liningAreaM2(wall.netWallAreaM2(), roof.roofAreaM2());
    int liningSheets = ins.liningSheetCount(liningArea);
    ShedCalculationResult.InsulationCalc insulationCalc =
        ins.hasInsulationOrLining()
            ? new ShedCalculationResult.InsulationCalc(
                insulatedArea, pirBoards, vclRolls, foilTapeRolls, liningArea, liningSheets)
            : ShedCalculationResult.InsulationCalc.NONE;
    int finishCoatingTins = params.finishSpec().coatingTinCount(wall.netWallAreaM2());
    RoofFinishPlanSupport.RoofFinishCalc roofFinishCalc =
        RoofFinishPlanSupport.calculate(params, roof);

    return new ShedCalculationResult(
        floorArea,
        supportsPerBearer,
        deeperOption,
        moreSupportsOption,
        selectedFloor,
        activeSupports,
        activeBearerRows,
        bearerTimberPlan.totalPurchasedLinearMeters(),
        floorJoistCount,
        floorTimberPlan.totalPurchasedLinearMeters(),
        joistHangers,
        osb18FloorSheets,
        flooring22Boards,
        wall.studSection(),
        wall.studCount(),
        wall.timberPlan().totalPurchasedLinearMeters(),
        wall.netWallAreaM2(),
        wall.osb9Sheets(),
        wall.claddingAreaM2(),
        wall.membraneRolls(),
        wall.claddingNailPacks(),
        roof.pitchDegrees(),
        roof.riseM(),
        roof.clearSpanM(),
        roof.roofAreaM2(),
        roof.rafterSection(),
        roof.rafterMemberCount(),
        roofTimberPlan.totalPurchasedLinearMeters(),
        roof.requiresPurlin(),
        roof.osb18Sheets(),
        roof.coveringKey(),
        roof.coveringQuantity(),
        totalScrewsBoxes,
        roof.roofLengthM(),
        roof.rafterCutLengthM(),
        roof.secondaryRafterLengthM(),
        wall.heightSpec(),
        birdsmouthSpec,
        bearerTimberPlan,
        floorTimberPlan,
        wall.timberPlan(),
        roofTimberPlan,
        floorDeckPlan,
        wallSheathingPlan,
        roofSheathingPlan,
        wall.windowCount(),
        quickJackSpec,
        insulationCalc,
        finishCoatingTins,
        roofFinishCalc);
  }

  private static TimberFramePlan computeBearerTimberPlan(int activeBearerRows, double lengthM) {
    if (activeBearerRows <= 0) {
      return TimberStockOptimizer.optimizeTimber("100x100mm Treated Timber", List.of(), 0, 0);
    }
    List<Integer> cuts = new ArrayList<>();
    List<Integer> singleRun = StockRunSplitter.splitRunToStock((int) Math.round(lengthM * 1000.0));
    for (int r = 0; r < activeBearerRows; r++) {
      cuts.addAll(singleRun);
    }
    return TimberStockOptimizer.optimizeTimber("100x100mm Treated Timber", cuts, 0, 0);
  }

  private static TimberFramePlan computeFloorTimberPlan(
      TimberSection section, int floorJoistCount, double widthM, double lengthM, int spacingMm) {
    List<Integer> cuts = new ArrayList<>();
    List<Integer> rimPieces = StockRunSplitter.splitRunToStock((int) Math.round(lengthM * 1000.0));
    cuts.addAll(rimPieces);
    cuts.addAll(rimPieces);

    int internalJoistLen =
        Math.max(100, (int) Math.round(widthM * 1000.0) - 2 * section.thicknessMm());
    for (int i = 0; i < floorJoistCount; i++) {
      cuts.add(internalJoistLen);
    }
    int nogginRows = widthM > TWO_ROW_NOGGIN_WIDTH_M ? 2 : 1;
    int nogginCount = nogginRows * Math.max(1, floorJoistCount - 1);
    int nogginLen = Math.max(100, spacingMm - section.thicknessMm());
    return TimberStockOptimizer.optimizeTimber(
        section.displayLabel(), cuts, nogginCount, nogginLen);
  }

  private static TimberFramePlan computeRoofTimberPlan(
      ShedParameters params, RoofCalc roof, double widthM, int spacingMm) {
    TimberSection section = roof.rafterSection();
    List<Integer> cuts = new ArrayList<>();
    int rafterCutMm = (int) Math.round(roof.rafterCutLengthM() * 1000.0);
    for (int i = 0; i < roof.rafterMemberCount(); i++) {
      cuts.add(rafterCutMm);
    }
    int blockingBays =
        roof.isMonoPitch()
            ? Math.max(1, roof.rafterMemberCount() - 1)
            : addPitchedRoofMembers(cuts, params, roof, widthM);
    int nogginLen = Math.max(100, spacingMm - section.thicknessMm());
    return TimberStockOptimizer.optimizeTimber(
        section.displayLabel(), cuts, 2 * blockingBays, nogginLen);
  }

  private static int addPitchedRoofMembers(
      List<Integer> cuts, ShedParameters params, RoofCalc roof, double widthM) {
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    int pairs = roof.rafterMemberCount() / 2;
    boolean isGambrel = lowerRoof.contains("barn") || lowerRoof.contains("gambrel");
    if (isGambrel) {
      int upperCutMm = (int) Math.round(roof.secondaryRafterLengthM() * 1000.0);
      for (int i = 0; i < roof.rafterMemberCount(); i++) {
        cuts.add(upperCutMm);
      }
    }
    cuts.addAll(StockRunSplitter.splitRunToStock((int) Math.round(roof.roofLengthM() * 1000.0)));
    double tieSpanM = isGambrel ? widthM * 0.75 : widthM;
    int tieCount = Math.max(2, (pairs + 1) / 2);
    List<Integer> tiePieces = StockRunSplitter.splitRunToStock((int) Math.round(tieSpanM * 1000.0));
    for (int i = 0; i < tieCount; i++) {
      cuts.addAll(tiePieces);
    }
    return Math.max(1, pairs - 1);
  }

  private static FloorSupportOption computeDeeperTimberOption(
      double width, int spacingMm, int supportsPerBearer) {
    double maxFloorSpan = UkSpanTables.maxFloorSpan(spacingMm);
    int bearerRows = Math.max(2, (int) Math.ceil(width / maxFloorSpan) + 1);
    double clearSpan = width / (bearerRows - 1);
    TimberSection section = UkSpanTables.selectFloorJoist(clearSpan, spacingMm);
    return new FloorSupportOption(
        "Deeper Timber Joists", bearerRows, bearerRows * supportsPerBearer, clearSpan, section);
  }

  private static FloorSupportOption computeMoreSupportsOption(
      double width, int spacingMm, int supportsPerBearer, int deeperBearerRows) {
    double max2x4Span = UkSpanTables.max2x4FloorSpan(spacingMm);
    int bearerRows = Math.max(deeperBearerRows + 1, (int) Math.ceil(width / max2x4Span) + 1);
    double clearSpan = width / (bearerRows - 1);
    TimberSection section = UkSpanTables.selectFloorJoist(clearSpan, spacingMm);
    return new FloorSupportOption(
        "More Ground Supports", bearerRows, bearerRows * supportsPerBearer, clearSpan, section);
  }

  private static FloorSupportOption selectFloorOption(
      ShedParameters params,
      FloorSupportOption deeperOption,
      FloorSupportOption moreSupportsOption) {
    if (params.isSolidBase()) {
      return new FloorSupportOption(
          "Solid Base Bearing",
          0,
          0,
          0.0,
          UkSpanTables.selectFloorJoist(1.0, params.studSpacingMm()));
    }
    return params.prefersMoreGroundSupports() ? moreSupportsOption : deeperOption;
  }

  private static int ceilSheets(double areaM2, double unitAreaM2) {
    return Math.max(1, (int) Math.ceil(areaM2 * STANDARD_WASTE_FACTOR / unitAreaM2));
  }
}
