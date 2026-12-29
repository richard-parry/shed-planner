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

  /**
   * Computes the complete shed engineering calculation, bill-of-materials inputs, and optimized
   * timber cutting plans.
   *
   * <p>Used as the primary entry point by the planning service to derive base supports, floor
   * framing, wall framing, roof geometry, sheet plans, insulation/lining, finishes, and QuickJack
   * layouts from normalized parameters.
   *
   * <p>Evaluates floor support options (deeper joists vs. more supports), selects the active floor
   * strategy (zeroing supports/bearers for solid bases and bearer timber for QuickJack), delegates
   * roof and wall calculations to {@link RoofPlanCalculator} and {@link WallPlanCalculator},
   * optimizes bearer/floor/roof timber stock, builds sheet-material plans via {@link
   * SheetMaterialCalculator}, estimates screw boxes and insulation/coating quantities, and returns
   * an immutable {@link ShedCalculationResult}.
   *
   * @param params normalized shed project parameters
   * @return full {@link ShedCalculationResult} containing structural, material, and stock data
   */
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

  /**
   * Builds the optimized timber stock plan for 100x100mm treated bearer beams.
   *
   * <p>Called by {@link #calculate(ShedParameters)} when elevated pier or ground-screw foundations
   * require bearer rows.
   *
   * <p>Returns an empty plan if {@code activeBearerRows <= 0}; otherwise splits {@code lengthM}
   * across UK stock lengths via {@link StockRunSplitter#splitRunToStock(int)}, repeats those cuts
   * for each bearer row, and optimizes them with {@link TimberStockOptimizer}.
   *
   * @param activeBearerRows number of bearer beam rows (0 when solid base or QuickJack)
   * @param lengthM total run length of each bearer row in meters
   * @return optimized {@link TimberFramePlan} for 100x100mm treated timber bearers
   */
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

  /**
   * Builds the optimized timber stock plan for the floor deck framing (rim joists, internal joists,
   * and noggins).
   *
   * <p>Called by {@link #calculate(ShedParameters)} to size and nest floor timber cuts into
   * standard UK stock lengths.
   *
   * <p>Splits {@code lengthM} into rim-joist pieces for both long sides, computes internal joist
   * length as {@code round(widthM * 1000) - 2 * section.thicknessMm()} (floored at 100mm) for
   * {@code floorJoistCount} joists, determines noggin rows (2 rows when {@code widthM > 2.4m},
   * otherwise 1) and noggin length ({@code spacingMm - thicknessMm}, min 100mm), and invokes {@link
   * TimberStockOptimizer}.
   *
   * @param section selected C24 floor joist timber section
   * @param floorJoistCount number of internal floor joists
   * @param widthM shed footprint width in meters
   * @param lengthM shed footprint length in meters
   * @param spacingMm joist center-to-center spacing in millimeters
   * @return optimized {@link TimberFramePlan} for the floor joists and noggins
   */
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

  /**
   * Builds the optimized timber stock plan for roof rafters, ridge/ties (when pitched), and eaves
   * blocking noggins.
   *
   * <p>Called by {@link #calculate(ShedParameters)} after roof geometry and rafter sections are
   * computed.
   *
   * <p>Adds {@code roof.rafterMemberCount()} rafter cuts of {@code roof.rafterCutLengthM()}, adds
   * mono-pitch blocking bays or delegates pitched roofs to {@link #addPitchedRoofMembers(List,
   * ShedParameters, RoofCalc, double)}, computes noggin length ({@code max(100, spacingMm -
   * section.thicknessMm())}), and optimizes with {@code 2 * blockingBays} noggins via {@link
   * TimberStockOptimizer}.
   *
   * @param params normalized shed parameters
   * @param roof calculated roof geometry and rafter metadata
   * @param widthM shed width in meters
   * @param spacingMm rafter center-to-center spacing in millimeters
   * @return optimized {@link TimberFramePlan} for the roof framing
   */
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

  /**
   * Appends ridge board, collar/ceiling tie, and gambrel upper-rafter cuts for pitched roof types
   * and returns the blocking bay count.
   *
   * <p>Called by {@link #computeRoofTimberPlan(ShedParameters, RoofCalc, double, int)} for
   * non-mono-pitch roofs.
   *
   * <p>For barn/gambrel roofs, adds secondary upper rafter cuts for each member and uses 75% of
   * {@code widthM} for tie spans; appends split ridge-board pieces for {@code roof.roofLengthM()},
   * adds {@code max(2, (pairs + 1) / 2)} collar/ceiling ties split across stock lengths, and
   * returns {@code max(1, pairs - 1)} blocking bays.
   *
   * @param cuts mutable list of cut lengths in millimeters to append members into
   * @param params normalized shed parameters used to detect barn/gambrel roofs
   * @param roof calculated roof geometry
   * @param widthM shed width in meters
   * @return number of rafter bay intervals requiring eaves blocking
   */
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

  /**
   * Computes the floor support option favoring fewer bearer rows with deeper C24 timber joists.
   *
   * <p>Called by {@link #calculate(ShedParameters)} to provide the default elevated floor option
   * and comparison alternative.
   *
   * <p>Looks up {@link UkSpanTables#maxFloorSpan(int)}, calculates the minimum bearer rows {@code
   * max(2, ceil(width / maxFloorSpan) + 1)}, computes clear span {@code width / (bearerRows - 1)},
   * and selects the required joist section via {@link UkSpanTables#selectFloorJoist(double, int)}.
   *
   * @param width shed width in meters
   * @param spacingMm joist center-to-center spacing in millimeters
   * @param supportsPerBearer number of ground supports along each bearer row
   * @return the {@link FloorSupportOption} using deeper joists
   */
  private static FloorSupportOption computeDeeperTimberOption(
      double width, int spacingMm, int supportsPerBearer) {
    double maxFloorSpan = UkSpanTables.maxFloorSpan(spacingMm);
    int bearerRows = Math.max(2, (int) Math.ceil(width / maxFloorSpan) + 1);
    double clearSpan = width / (bearerRows - 1);
    TimberSection section = UkSpanTables.selectFloorJoist(clearSpan, spacingMm);
    return new FloorSupportOption(
        "Deeper Timber Joists", bearerRows, bearerRows * supportsPerBearer, clearSpan, section);
  }

  /**
   * Computes the floor support option favoring more bearer rows/supports to allow shallower 2x4
   * joists.
   *
   * <p>Called by {@link #calculate(ShedParameters)} to offer an alternative support strategy when
   * the user prefers extra ground supports over deeper timber.
   *
   * <p>Looks up {@link UkSpanTables#max2x4FloorSpan(int)}, chooses bearer rows as {@code
   * max(deeperBearerRows + 1, ceil(width / max2x4Span) + 1)}, derives clear span {@code width /
   * (bearerRows - 1)}, and selects the matching section via {@link
   * UkSpanTables#selectFloorJoist(double, int)}.
   *
   * @param width shed width in meters
   * @param spacingMm joist center-to-center spacing in millimeters
   * @param supportsPerBearer number of ground supports along each bearer row
   * @param deeperBearerRows bearer row count from {@link #computeDeeperTimberOption(double, int,
   *     int)} so this option always uses strictly more rows
   * @return the {@link FloorSupportOption} using additional ground supports
   */
  private static FloorSupportOption computeMoreSupportsOption(
      double width, int spacingMm, int supportsPerBearer, int deeperBearerRows) {
    double max2x4Span = UkSpanTables.max2x4FloorSpan(spacingMm);
    int bearerRows = Math.max(deeperBearerRows + 1, (int) Math.ceil(width / max2x4Span) + 1);
    double clearSpan = width / (bearerRows - 1);
    TimberSection section = UkSpanTables.selectFloorJoist(clearSpan, spacingMm);
    return new FloorSupportOption(
        "More Ground Supports", bearerRows, bearerRows * supportsPerBearer, clearSpan, section);
  }

  /**
   * Selects the active {@link FloorSupportOption} based on foundation type and user support
   * preference.
   *
   * <p>Called by {@link #calculate(ShedParameters)} to determine bearer counts, support counts, and
   * joist section sizing.
   *
   * <p>Returns a zero-support {@code "Solid Base Bearing"} option with a 1.0m reference joist
   * selection when {@link ShedParameters#isSolidBase()} is {@code true}; otherwise returns {@code
   * moreSupportsOption} if {@link ShedParameters#prefersMoreGroundSupports()} is {@code true}, or
   * {@code deeperOption}.
   *
   * @param params normalized shed parameters
   * @param deeperOption precomputed deeper-joist option
   * @param moreSupportsOption precomputed more-supports option
   * @return the active {@link FloorSupportOption}
   */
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

  /**
   * Calculates the minimum number of floor sheets or boards required including a 10% waste
   * allowance.
   *
   * <p>Called by {@link #calculate(ShedParameters)} for both 18mm OSB3 sheets and 22mm flooring
   * boards.
   *
   * <p>Multiplies {@code areaM2} by {@link #STANDARD_WASTE_FACTOR} (1.10), divides by {@code
   * unitAreaM2}, rounds up via {@link Math#ceil(double)}, and enforces a minimum of 1.
   *
   * @param areaM2 net floor area in square meters
   * @param unitAreaM2 coverage area of a single sheet or board in square meters
   * @return whole number of sheets or boards required (at least 1)
   */
  private static int ceilSheets(double areaM2, double unitAreaM2) {
    return Math.max(1, (int) Math.ceil(areaM2 * STANDARD_WASTE_FACTOR / unitAreaM2));
  }
}
