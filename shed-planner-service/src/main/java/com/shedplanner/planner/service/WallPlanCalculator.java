package com.shedplanner.planner.service;

import com.shedplanner.planner.service.RoofPlanCalculator.RoofCalc;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Computes wall framing stud sizing, heights, timber stock plans, and sheathing/cladding areas. */
@SuppressWarnings("PMD.TooManyMethods")
final class WallPlanCalculator {

  private static final double OSB_SHEET_AREA_M2 = 2.44 * 1.22;
  private static final double STANDARD_WASTE_FACTOR = 1.10;
  private static final double FEATHER_BOARD_WASTE_FACTOR = 1.15;
  static final int DOOR_ROUGH_HEIGHT_MM = 1900;
  static final int SINGLE_DOOR_ROUGH_WIDTH_MM = 850;
  static final int DOUBLE_DOOR_ROUGH_WIDTH_MM = 1500;
  static final int WINDOW_OPENING_WIDTH_MM = 600;
  static final int WINDOW_OPENING_HEIGHT_MM = 600;
  private static final double MEMBRANE_ROLL_AREA_M2 = 37.5;
  private static final double CLADDING_NAILS_M2_PER_PACK = 25.0;

  private WallPlanCalculator() {}

  /**
   * Returns the rough structural opening width for the configured shed door in millimetres. Used by
   * wall framing and instruction builders to size door headers and lintels.
   *
   * <p>Internally parses the configured door type via {@link ShedParameters#parsedDoorType()} and
   * delegates to {@link ShedDoorType#roughWidthMm()}.
   *
   * @param params shed configuration parameters specifying the door type
   * @return door rough opening width in millimetres
   */
  static int doorRoughWidthMm(ShedParameters params) {
    return params.parsedDoorType().roughWidthMm();
  }

  /**
   * Returns the rough structural opening height for the configured shed door in millimetres. Used
   * when sizing jack studs and door framing openings.
   *
   * <p>Internally parses the configured door type via {@link ShedParameters#parsedDoorType()} and
   * delegates to {@link ShedDoorType#roughHeightMm()}.
   *
   * @param params shed configuration parameters specifying the door type
   * @return door rough opening height in millimetres
   */
  static int doorRoughHeightMm(ShedParameters params) {
    return params.parsedDoorType().roughHeightMm();
  }

  /**
   * Returns the square rough opening dimension for the configured window type in millimetres. Used
   * to size window headers, sills, cripple studs, and glazing opening areas.
   *
   * <p>Internally reads the openings configuration from {@code params} and delegates to the
   * configured window type's {@code roughOpeningSizeMm()} accessor.
   *
   * @param params shed configuration parameters containing the openings configuration
   * @return window rough opening width and height in millimetres
   */
  static int windowOpeningSizeMm(ShedParameters params) {
    return params.openingsConfig().windowType().roughOpeningSizeMm();
  }

  /**
   * Computes all wall framing, height, timber stock, sheathing, cladding, membrane, and fastener
   * quantities for a shed design. Called during overall shed plan calculation after roof geometry
   * has been resolved.
   *
   * <p>Internally selects the wall stud section from UK span tables, calculates stud counts per
   * perimeter wall as {@code ceil(span / spacingM) + 1} with corner allowances, resolves window
   * count, delegates wall height and timber stock optimization to {@link #computeWallHeightSpec}
   * and {@link #computeWallTimberPlan}, subtracts door and window opening areas from gross wall
   * plus gable area (floored at {@code 1.0} m2), and derives OSB3 sheets, cladding area (15% waste
   * for feather-edge cladding, 10% otherwise), breather membrane rolls, and nail packs.
   *
   * @param params validated shed configuration parameters
   * @param width shed width in metres
   * @param length shed length in metres
   * @param height nominal eaves wall height in metres
   * @param spacingMm stud spacing in millimetres
   * @param spacingM stud spacing in metres
   * @param roof precomputed roof geometry including mono-pitch rise, slope axis, and gable area
   * @return aggregated {@link WallCalc} record containing structural and material wall quantities
   */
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
    int windowCount = WallFrameSpec.totalWindowCount(params);

    int taperedWallStuds = roof.slopeAlongLength() ? lengthWallStuds : widthWallStuds;
    WallHeightSpec heightSpec = computeWallHeightSpec(height, studSection, roof, taperedWallStuds);
    TimberFramePlan wallTimberPlan =
        computeWallTimberPlan(
            params, studSection, lengthWallStuds, widthWallStuds, roof, heightSpec, windowCount);

    double perimeter = 2.0 * (width + length);
    double grossWallArea = perimeter * height + roof.gableExtraAreaM2();
    double doorArea = computeDoorOpeningArea(params);
    double windowArea = computeWindowOpeningArea(params, windowCount);
    double netWallArea = Math.max(1.0, grossWallArea - doorArea - windowArea);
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
        nailPacks,
        windowCount);
  }

  /**
   * Derives wall heights, stud cut lengths, and tapered bay step increments from eaves height and
   * roof pitch geometry. Used to populate {@link WallHeightSpec} for framing cut lists and
   * instructions.
   *
   * <p>Internally deducts three plate thicknesses ({@code 3 * studSection.thicknessMm()}) for sole
   * and double top plates, sets the high wall height by adding roof rise when {@code roof} is
   * mono-pitch (otherwise matching low wall height), clamps stud cuts to at least {@code 100} mm,
   * and divides the stud height delta across {@code taperedWallStuds - 1} bays to compute the
   * rounded step per bay.
   *
   * @param height nominal eaves height in metres
   * @param studSection selected wall stud timber section
   * @param roof precomputed roof geometry determining mono-pitch status, rise, and slope direction
   * @param taperedWallStuds number of studs along the sloped wall axis
   * @return computed {@link WallHeightSpec} describing low/high walls, stud cuts, and bay steps
   */
  private static WallHeightSpec computeWallHeightSpec(
      double height, TimberSection studSection, RoofCalc roof, int taperedWallStuds) {
    int plateDeductionMm = 3 * studSection.thicknessMm();
    int lowWallHeightMm = (int) Math.round(height * 1000.0);
    int highWallHeightMm =
        roof.isMonoPitch() ? (int) Math.round((height + roof.riseM()) * 1000.0) : lowWallHeightMm;
    int lowStudCutMm = Math.max(100, lowWallHeightMm - plateDeductionMm);
    int highStudCutMm = Math.max(100, highWallHeightMm - plateDeductionMm);
    int stepPerBayMm =
        roof.isMonoPitch() && taperedWallStuds > 1
            ? (int) Math.round((highStudCutMm - lowStudCutMm) / (double) (taperedWallStuds - 1))
            : 0;
    return new WallHeightSpec(
        roof.isMonoPitch(),
        lowWallHeightMm,
        highWallHeightMm,
        lowStudCutMm,
        highStudCutMm,
        stepPerBayMm,
        roof.slopeAlongLength());
  }

  /**
   * Generates the full wall timber cut list and optimizes it against standard stock lengths. Used
   * to produce stock counts, offcut reuse metrics, and waste totals for wall framing.
   *
   * <p>Internally collects sole and double top plate runs and wall studs by delegating to
   * mono-pitch-along-length, mono-pitch-along-width, or uniform wall cut helpers based on {@code
   * roof}, appends door jack studs (4 for bi-fold openings, 2 otherwise) and lintel headers
   * (doubled for wide openings), adds window framing members via {@link #addWindowFramingCuts},
   * computes mid-height noggin count and length from the perimeter and stud spacing, and runs
   * {@link TimberStockOptimizer#optimizeTimber}.
   *
   * @param params shed configuration parameters
   * @param studSection selected wall stud timber section
   * @param lengthWallStuds stud count along one length wall
   * @param widthWallStuds stud count along one width wall
   * @param roof precomputed roof geometry
   * @param heightSpec wall height and stud cut specification
   * @param windowCount total number of windows to frame
   * @return optimized {@link TimberFramePlan} for wall plates, studs, openings, and noggins
   */
  private static TimberFramePlan computeWallTimberPlan(
      ShedParameters params,
      TimberSection studSection,
      int lengthWallStuds,
      int widthWallStuds,
      RoofCalc roof,
      WallHeightSpec heightSpec,
      int windowCount) {
    double width = params.widthMeters();
    double length = params.lengthMeters();
    int spacingMm = params.studSpacingMm();
    double spacingM = spacingMm / 1000.0;
    ShedDoorType dt = params.parsedDoorType();
    List<Integer> cuts = new ArrayList<>();
    int endInnerWidth = Math.max(100, (int) Math.round(width * 1000.0) - 2 * studSection.depthMm());
    if (roof.isMonoPitch() && roof.slopeAlongLength()) {
      addMonoPitchAlongLengthWallCuts(
          cuts,
          (int) Math.round(length * 1000.0),
          endInnerWidth,
          lengthWallStuds,
          widthWallStuds,
          roof,
          heightSpec);
    } else {
      List<Integer> longPlate = StockRunSplitter.splitRunToStock((int) Math.round(length * 1000.0));
      for (int i = 0; i < 6; i++) {
        cuts.addAll(longPlate);
      }
      if (roof.isMonoPitch()) {
        addMonoPitchWallCuts(
            cuts, endInnerWidth, lengthWallStuds, widthWallStuds, roof, heightSpec);
      } else {
        addUniformWallCuts(cuts, endInnerWidth, lengthWallStuds, widthWallStuds, heightSpec);
      }
    }
    int jackLen = Math.min(dt.roughHeightMm(), heightSpec.lowStudCutMm());
    int jackCount = dt.isFullOpeningBiFold() ? 4 : 2;
    for (int i = 0; i < jackCount; i++) {
      cuts.add(jackLen);
    }
    int doorRoughWidth = dt.roughWidthMm();
    int headerLen = doorRoughWidth + 2 * studSection.thicknessMm();
    cuts.add(headerLen);
    if (dt.isWideOpening()) {
      cuts.add(headerLen);
    }
    addWindowFramingCuts(cuts, windowCount, windowOpeningSizeMm(params), studSection.thicknessMm());

    double perimeter = 2.0 * (width + length);
    int wallNoggins = Math.max(4, (int) Math.ceil(perimeter / spacingM) - 2);
    int nogginLen = Math.max(100, spacingMm - studSection.thicknessMm());
    return TimberStockOptimizer.optimizeTimber(
        studSection.displayLabel(), cuts, wallNoggins, nogginLen);
  }

  /**
   * Appends lintel, sill, and cripple framing cuts for each window opening to the timber cut list.
   * Called while building the wall timber cut list when one or more windows are present.
   *
   * <p>Internally returns immediately when {@code windowCount <= 0}; otherwise computes a header
   * length of {@code winSizeMm + 2 * studThicknessMm} and adds one header plus three {@code
   * winSizeMm} sill/cripple cuts per window to {@code cuts}.
   *
   * @param cuts mutable list of required timber cut lengths in millimetres
   * @param windowCount total number of windows in the shed walls
   * @param winSizeMm rough square window opening size in millimetres
   * @param studThicknessMm thickness of a single wall stud in millimetres
   */
  private static void addWindowFramingCuts(
      List<Integer> cuts, int windowCount, int winSizeMm, int studThicknessMm) {
    if (windowCount <= 0) {
      return;
    }
    int headerLen = winSizeMm + 2 * studThicknessMm;
    for (int i = 0; i < windowCount; i++) {
      cuts.add(headerLen);
      cuts.add(winSizeMm);
      cuts.add(winSizeMm);
      cuts.add(winSizeMm);
    }
  }

  /**
   * Appends wall plate and tapered stud cuts for mono-pitch roofs that slope along the shed length.
   * Used when {@code roof.isMonoPitch()} and {@code roof.slopeAlongLength()} are both true.
   *
   * <p>Internally splits inner end-wall plate runs six times (three plates per end wall), adds two
   * level long sole plates, computes raked top-plate length as {@code round(lengthMm /
   * cos(pitchRadians))} and splits it four times for double top plates, adds {@code widthWallStuds}
   * pairs of high and low studs, and linearly interpolates stud cuts from {@code highStudCutMm} to
   * {@code lowStudCutMm} along both length walls.
   *
   * @param cuts mutable list of required timber cut lengths in millimetres
   * @param lengthMm full shed length in millimetres
   * @param endInnerWidth inner framing width of each end wall between side walls in millimetres
   * @param lengthWallStuds stud count along each length wall
   * @param widthWallStuds stud count along each width wall
   * @param roof precomputed roof geometry providing roof pitch in degrees
   * @param heightSpec wall height specification providing high and low stud cut lengths
   */
  private static void addMonoPitchAlongLengthWallCuts(
      List<Integer> cuts,
      int lengthMm,
      int endInnerWidth,
      int lengthWallStuds,
      int widthWallStuds,
      RoofCalc roof,
      WallHeightSpec heightSpec) {
    List<Integer> endPlate = StockRunSplitter.splitRunToStock(endInnerWidth);
    for (int i = 0; i < 6; i++) {
      cuts.addAll(endPlate);
    }
    List<Integer> levelLongSole = StockRunSplitter.splitRunToStock(lengthMm);
    cuts.addAll(levelLongSole);
    cuts.addAll(levelLongSole);
    int rakedPlateMm = (int) Math.round(lengthMm / Math.cos(Math.toRadians(roof.pitchDegrees())));
    List<Integer> rakedLongPlate = StockRunSplitter.splitRunToStock(rakedPlateMm);
    for (int i = 0; i < 4; i++) {
      cuts.addAll(rakedLongPlate);
    }
    for (int i = 0; i < widthWallStuds; i++) {
      cuts.add(heightSpec.highStudCutMm());
      cuts.add(heightSpec.lowStudCutMm());
    }
    int studDelta = heightSpec.highStudCutMm() - heightSpec.lowStudCutMm();
    for (int side = 0; side < 2; side++) {
      for (int i = 0; i < lengthWallStuds; i++) {
        double ratio = lengthWallStuds > 1 ? i / (double) (lengthWallStuds - 1) : 0.0;
        cuts.add((int) Math.round(heightSpec.highStudCutMm() - ratio * studDelta));
      }
    }
  }

  /**
   * Appends wall plate and tapered stud cuts for mono-pitch roofs that slope across the shed width.
   * Used when {@code roof.isMonoPitch()} is true and {@code roof.slopeAlongLength()} is false.
   *
   * <p>Internally adds two level end-wall sole plates, computes raked end-wall top-plate length as
   * {@code round(endInnerWidth / cos(pitchRadians))} and splits it four times for double top
   * plates, adds {@code lengthWallStuds} pairs of high and low studs for the long walls, and
   * linearly interpolates stud cuts from {@code highStudCutMm} to {@code lowStudCutMm} across both
   * width end walls.
   *
   * @param cuts mutable list of required timber cut lengths in millimetres
   * @param endInnerWidth inner framing width of each end wall in millimetres
   * @param lengthWallStuds stud count along each length wall
   * @param widthWallStuds stud count along each width wall
   * @param roof precomputed roof geometry providing roof pitch in degrees
   * @param heightSpec wall height specification providing high and low stud cut lengths
   */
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

  /**
   * Calculates the total door opening area to deduct from gross wall area for sheathing and
   * cladding calculations. Used by {@link #computeWalls}.
   *
   * <p>Internally sums {@link ShedOpening#areaM2()} across active manual door openings when manual
   * openings are configured, or falls back to the single/double door rough width multiplied by
   * rough height converted from millimetres to square metres.
   *
   * @param params shed configuration parameters containing openings config and door type
   * @return total door opening area in square metres
   */
  private static double computeDoorOpeningArea(ShedParameters params) {
    if (params.openingsConfig().hasActiveManualOpenings()) {
      return params.openingsConfig().manualOpenings().stream()
          .filter(ShedOpening::isDoor)
          .mapToDouble(ShedOpening::areaM2)
          .sum();
    }
    ShedDoorType dt = params.parsedDoorType();
    return dt.roughWidthMm() / 1000.0 * dt.roughHeightMm() / 1000.0;
  }

  /**
   * Calculates the total window opening area to deduct from gross wall area for sheathing and
   * cladding calculations. Used by {@link #computeWalls}.
   *
   * <p>Internally sums {@link ShedOpening#areaM2()} across active manual window openings when
   * manual openings are configured, or multiplies {@code windowCount} by the square of the
   * configured window rough opening dimension in metres.
   *
   * @param params shed configuration parameters containing openings config
   * @param windowCount total number of windows resolved for the shed
   * @return total window opening area in square metres
   */
  private static double computeWindowOpeningArea(ShedParameters params, int windowCount) {
    if (params.openingsConfig().hasActiveManualOpenings()) {
      return params.openingsConfig().manualOpenings().stream()
          .filter(ShedOpening::isWindow)
          .mapToDouble(ShedOpening::areaM2)
          .sum();
    }
    double winSideM = windowOpeningSizeMm(params) / 1000.0;
    return windowCount * winSideM * winSideM;
  }

  /**
   * Appends end-wall plates and uniform-height studs for apex and gable roofs with level eaves on
   * all four walls. Called by {@link #computeWallTimberPlan} when the roof is not mono-pitch.
   *
   * <p>Internally splits {@code endInnerWidth} into stock runs six times for the sole and double
   * top plates of both end walls, and adds {@code 2 * lengthWallStuds + 2 * widthWallStuds} uniform
   * studs at {@code heightSpec.lowStudCutMm()}.
   *
   * @param cuts mutable list of required timber cut lengths in millimetres
   * @param endInnerWidth inner framing width of each end wall in millimetres
   * @param lengthWallStuds stud count along each length wall
   * @param widthWallStuds stud count along each width wall
   * @param heightSpec wall height specification providing the uniform stud cut length
   */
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
      int claddingNailPacks,
      int windowCount) {}
}
