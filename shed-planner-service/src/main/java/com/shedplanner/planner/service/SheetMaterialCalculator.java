package com.shedplanner.planner.service;

import com.shedplanner.planner.service.RoofPlanCalculator.RoofCalc;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.Locale;

/** Computes sheet/board layout summaries, waste areas, and offcut reuse notes. */
final class SheetMaterialCalculator {

  static final int OSB_LENGTH_MM = 2440;
  static final int OSB_WIDTH_MM = 1220;
  static final int FLOOR_BOARD_LENGTH_MM = 2400;
  static final int FLOOR_BOARD_WIDTH_MM = 600;

  private SheetMaterialCalculator() {}

  /**
   * Builds the sheet/board cutting layout, waste metrics, and offcut reuse summary for the floor
   * deck.
   *
   * <p>Called by {@link ShedPlanCalculator#calculate(ShedParameters)} for Stage 2 floor planning
   * and instructions.
   *
   * <p>Branches on {@link ShedParameters#usesFlooringBoards22mm()} between 2400x600mm 22mm P5
   * T&amp;G flooring boards and 2440x1220mm 18mm OSB3 sheets; computes course counts across {@code
   * widthM}, final rip-strip width via {@link #remainderWidth(int, int)}, purchased vs. net area,
   * waste percentage, and returns a {@link SheetMaterialPlan}.
   *
   * @param params normalized shed parameters
   * @param widthM shed width in meters
   * @param lengthM shed length in meters
   * @param osb18Sheets precomputed 18mm OSB3 sheet count
   * @param boards22 precomputed 22mm flooring board count
   * @return populated {@link SheetMaterialPlan} for floor decking
   */
  static SheetMaterialPlan buildFloorDeckPlan(
      ShedParameters params, double widthM, double lengthM, int osb18Sheets, int boards22) {
    double netArea = widthM * lengthM;
    int widthMm = (int) Math.round(widthM * 1000.0);
    int lengthMm = (int) Math.round(lengthM * 1000.0);
    if (params.usesFlooringBoards22mm()) {
      int courses = (int) Math.ceil(widthMm / (double) FLOOR_BOARD_WIDTH_MM);
      int lastStripMm = remainderWidth(widthMm, FLOOR_BOARD_WIDTH_MM);
      double purchasedArea = boards22 * (FLOOR_BOARD_LENGTH_MM * FLOOR_BOARD_WIDTH_MM / 1e6);
      double wasteArea = Math.max(0.0, purchasedArea - netArea);
      double wastePct = purchasedArea > 0 ? wasteArea / purchasedArea * 100.0 : 0.0;
      String layout =
          String.format(
              Locale.ROOT,
              "%d staggered rows along %.1fm length (%dmm final rip strip)",
              courses,
              lengthM,
              lastStripMm);
      return new SheetMaterialPlan(
          "22mm P5 T&G Flooring Board",
          FLOOR_BOARD_LENGTH_MM,
          FLOOR_BOARD_WIDTH_MM,
          boards22,
          purchasedArea,
          netArea,
          wasteArea,
          wastePct,
          layout,
          "Start each next row with the end offcut (>=300mm) to minimize waste.");
    }
    int courses = (int) Math.ceil(widthMm / (double) OSB_WIDTH_MM);
    int lastStripMm = remainderWidth(widthMm, OSB_WIDTH_MM);
    double purchasedArea = osb18Sheets * (OSB_LENGTH_MM * OSB_WIDTH_MM / 1e6);
    double wasteArea = Math.max(0.0, purchasedArea - netArea);
    double wastePct = purchasedArea > 0 ? wasteArea / purchasedArea * 100.0 : 0.0;
    String layout =
        String.format(
            Locale.ROOT,
            "%d courses across %.1fm width (%dmm final rip strip) along %dmm length",
            courses,
            widthM,
            lastStripMm,
            lengthMm);
    return new SheetMaterialPlan(
        "18mm OSB3 Structural Sheet",
        OSB_LENGTH_MM,
        OSB_WIDTH_MM,
        osb18Sheets,
        purchasedArea,
        netArea,
        wasteArea,
        wastePct,
        layout,
        "Reuse end offcuts to start staggered courses; trim strips can form small shelf cleats.");
  }

  /**
   * Builds the 9mm OSB3 wall sheathing layout, waste summary, and offcut reuse guidance.
   *
   * <p>Called by {@link ShedPlanCalculator#calculate(ShedParameters)} for wall sheathing reporting.
   *
   * <p>Computes purchased area, waste area, and waste percentage from {@code osb9Sheets} and {@code
   * netWallAreaM2}, then formats layout and reuse notes based on whether {@code wallSpec} is
   * mono-pitch exceeding 2440mm sheet length, standard mono-pitch, or symmetric eaves/gable walls.
   *
   * @param netWallAreaM2 total net wall and gable area excluding openings, in square meters
   * @param osb9Sheets required number of 9mm OSB3 sheets
   * @param wallSpec wall height specification indicating mono-pitch vs. uniform eaves
   * @return populated {@link SheetMaterialPlan} for wall sheathing
   */
  static SheetMaterialPlan buildWallSheathingPlan(
      double netWallAreaM2, int osb9Sheets, WallHeightSpec wallSpec) {
    double purchasedArea = osb9Sheets * (OSB_LENGTH_MM * OSB_WIDTH_MM / 1e6);
    double wasteArea = Math.max(0.0, purchasedArea - netWallAreaM2);
    double wastePct = purchasedArea > 0 ? wasteArea / purchasedArea * 100.0 : 0.0;
    String layout;
    String reuseNote;
    if (wallSpec.monoPitch() && wallSpec.highWallHeightMm() > OSB_LENGTH_MM) {
      int topInfillMm = wallSpec.highWallHeightMm() - OSB_LENGTH_MM;
      layout =
          String.format(
              Locale.ROOT,
              "Vertical sheets on low wall (%dmm); high wall (%dmm) needs %dmm horizontal top strip",
              wallSpec.lowWallHeightMm(),
              wallSpec.highWallHeightMm(),
              topInfillMm);
      reuseNote =
          "Cut tapered end triangles and the high-wall top strip from full-sheet and door-cutout offcuts.";
    } else if (wallSpec.monoPitch()) {
      layout =
          String.format(
              Locale.ROOT,
              "Vertical sheets covering low wall (%dmm), high wall (%dmm), and raked end walls",
              wallSpec.lowWallHeightMm(),
              wallSpec.highWallHeightMm());
      reuseNote =
          "Use height trim offcuts and door cutout (~0.85x1.9m) for tapered end infill and gussets.";
    } else {
      int trimMm = Math.max(0, OSB_LENGTH_MM - wallSpec.lowWallHeightMm());
      layout =
          String.format(
              Locale.ROOT,
              "Vertical 1220mm-wide sheets (%dmm height trim per sheet) plus gable triangles",
              trimMm);
      reuseNote =
          "Reuse door cutout and top trim strips for gable triangles, lintel packing, and corner bracing.";
    }
    return new SheetMaterialPlan(
        "9mm OSB3 Wall Sheathing",
        OSB_LENGTH_MM,
        OSB_WIDTH_MM,
        osb9Sheets,
        purchasedArea,
        netWallAreaM2,
        wasteArea,
        wastePct,
        layout,
        reuseNote);
  }

  /**
   * Builds the 18mm OSB3 roof decking layout, waste summary, and offcut reuse guidance.
   *
   * <p>Called by {@link ShedPlanCalculator#calculate(ShedParameters)} for roof decking instructions
   * and summaries.
   *
   * <p>Calculates total purchased sheet area, waste area, and waste percentage relative to {@code
   * roof.roofAreaM2()}, determines slope span from primary (plus secondary for gambrel/barn) rafter
   * cut lengths, computes staggered course count and final top rip strip via {@link
   * #remainderWidth(int, int)}, and returns a {@link SheetMaterialPlan}.
   *
   * @param roof calculated roof geometry and area
   * @param osb18RoofSheets required number of 18mm OSB3 roof decking sheets
   * @return populated {@link SheetMaterialPlan} for roof sheathing
   */
  static SheetMaterialPlan buildRoofSheathingPlan(RoofCalc roof, int osb18RoofSheets) {
    double purchasedArea = osb18RoofSheets * (OSB_LENGTH_MM * OSB_WIDTH_MM / 1e6);
    double wasteArea = Math.max(0.0, purchasedArea - roof.roofAreaM2());
    double wastePct = purchasedArea > 0 ? wasteArea / purchasedArea * 100.0 : 0.0;
    double slopeSpanMm =
        roof.isMonoPitch()
            ? roof.rafterCutLengthM() * 1000.0
            : (roof.rafterCutLengthM() + roof.secondaryRafterLengthM()) * 1000.0;
    int coursesPerSlope = (int) Math.ceil(slopeSpanMm / OSB_WIDTH_MM);
    int lastRipMm = remainderWidth((int) Math.round(slopeSpanMm), OSB_WIDTH_MM);
    String slopeLabel = roof.isMonoPitch() ? "single slope" : "each slope";
    String layout =
        String.format(
            Locale.ROOT,
            "%d staggered courses up %s (%dmm top rip strip) across %.2fm roof length (incl. 300mm overhangs)",
            coursesPerSlope,
            slopeLabel,
            lastRipMm,
            roof.roofLengthM());
    return new SheetMaterialPlan(
        "18mm OSB3 Roof Decking",
        OSB_LENGTH_MM,
        OSB_WIDTH_MM,
        osb18RoofSheets,
        purchasedArea,
        roof.roofAreaM2(),
        wasteArea,
        wastePct,
        layout,
        "Reuse end offcuts to stagger subsequent courses and save narrow rip strips for fascia/soffit cleats.");
  }

  /**
   * Computes the width in millimeters of the final ripped sheet or board strip across a span.
   *
   * <p>Called by floor and roof sheet-layout builders to report the closing course strip width.
   *
   * <p>Computes {@code spanMm % sheetWidthMm} and returns {@code sheetWidthMm} when the remainder
   * is zero (exact multiple) or the positive remainder otherwise.
   *
   * @param spanMm total span dimension in millimeters
   * @param sheetWidthMm nominal width of a single sheet or board in millimeters
   * @return width of the final course in millimeters (between {@code 1} and {@code sheetWidthMm})
   */
  private static int remainderWidth(int spanMm, int sheetWidthMm) {
    int rem = spanMm % sheetWidthMm;
    return rem == 0 ? sheetWidthMm : rem;
  }
}
