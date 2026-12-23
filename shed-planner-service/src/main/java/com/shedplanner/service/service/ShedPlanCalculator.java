package com.shedplanner.service.service;

import com.shedplanner.service.service.RoofPlanCalculator.RoofCalc;
import com.shedplanner.service.service.ShedCalculationResult.FloorSupportOption;
import com.shedplanner.service.service.UkSpanTables.TimberSection;
import java.util.Locale;

/** Pure engineering calculator producing material quantities from shed parameters. */
public final class ShedPlanCalculator {

  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double FLOORING_BOARD_AREA_M2 = 2.40 * 0.60;
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double FEATHER_BOARD_WASTE_FACTOR = 1.15;
  private static final double DOOR_OPENING_AREA_M2 = 0.85 * 1.90;
  private static final double MAX_BEARER_SUPPORT_SPACING_M = 1.5;
  private static final double MEMBRANE_ROLL_AREA_M2 = 37.5;
  private static final double CLADDING_NAILS_M2_PER_PACK = 25.0;
  private static final double SCREWS_M2_PER_BOX = 25.0;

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
    int bearerLinearM =
        params.isSolidBase()
            ? 0
            : (int) Math.ceil(activeBearerRows * UkSpanTables.roundToStockLength(length));

    int floorJoistCount = (int) Math.ceil(length / spacingM) + 1;
    double floorTimberM =
        floorJoistCount * UkSpanTables.roundToStockLength(width)
            + 2.0 * UkSpanTables.roundToStockLength(length);
    int floorJoistLinearM = (int) Math.ceil(floorTimberM);
    int joistHangers = floorJoistCount * 2;

    int osb18FloorSheets = ceilSheets(floorArea, STANDARD_WASTE_FACTOR, OSB_SHEET_AREA_M2);
    int flooring22Boards = ceilSheets(floorArea, STANDARD_WASTE_FACTOR, FLOORING_BOARD_AREA_M2);

    RoofCalc roof = RoofPlanCalculator.computeRoof(params, width, length, spacingMm, spacingM);
    WallCalc wall = computeWalls(params, width, length, height, spacingMm, spacingM, roof);

    int totalScrewsBoxes =
        Math.max(
            2,
            (int)
                Math.ceil(
                    (floorArea + wall.netWallAreaM2() + roof.roofAreaM2()) / SCREWS_M2_PER_BOX));

    return new ShedCalculationResult(
        floorArea,
        supportsPerBearer,
        deeperOption,
        moreSupportsOption,
        selectedFloor,
        activeSupports,
        activeBearerRows,
        bearerLinearM,
        floorJoistCount,
        floorJoistLinearM,
        joistHangers,
        osb18FloorSheets,
        flooring22Boards,
        wall.studSection(),
        wall.studCount(),
        wall.timberLinearMeters(),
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
        roof.timberLinearMeters(),
        roof.requiresPurlin(),
        roof.osb18Sheets(),
        roof.coveringKey(),
        roof.coveringQuantity(),
        totalScrewsBoxes);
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

  private static WallCalc computeWalls(
      ShedParameters params,
      double width,
      double length,
      double height,
      int spacingMm,
      double spacingM,
      RoofCalc roof) {
    TimberSection studSection = UkSpanTables.selectWallStud(width, length, height, spacingMm);
    int frontBackStuds = 2 * ((int) Math.ceil(length / spacingM) + 1) + 2;
    int sideStuds = 2 * ((int) Math.ceil(width / spacingM) + 1);
    int studCount = frontBackStuds + sideStuds;
    double perimeter = 2.0 * (width + length);
    int wallTimberM =
        (int) Math.ceil((studCount * height + 4.0 * perimeter) * STANDARD_WASTE_FACTOR);

    double grossWallArea = perimeter * height + roof.gableExtraAreaM2();
    double netWallArea = Math.max(1.0, grossWallArea - DOOR_OPENING_AREA_M2);
    int osb9Sheets = ceilSheets(netWallArea, STANDARD_WASTE_FACTOR, OSB_SHEET_AREA_M2);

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
        wallTimberM,
        netWallArea,
        osb9Sheets,
        claddingAreaM2,
        membraneRolls,
        nailPacks);
  }

  private static int ceilSheets(double areaM2, double wasteFactor, double unitAreaM2) {
    return Math.max(1, (int) Math.ceil(areaM2 * wasteFactor / unitAreaM2));
  }

  private record WallCalc(
      TimberSection studSection,
      int studCount,
      int timberLinearMeters,
      double netWallAreaM2,
      int osb9Sheets,
      int claddingAreaM2,
      int membraneRolls,
      int claddingNailPacks) {}
}
