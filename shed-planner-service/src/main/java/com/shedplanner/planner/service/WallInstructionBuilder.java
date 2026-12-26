package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.Locale;

/**
 * Generates detailed Stage 3 wall framing, door rough opening, ledged-and-braced door construction,
 * and window frame instructions tailored to single or double doors and roof wall profiles.
 */
final class WallInstructionBuilder {

  private static final String OVERVIEW_HEADING = "Overview:%n";
  private static final String STEPS_HEADING = "%n%nStep-by-Step Guide:%n";
  private static final String NOTES_HEADING = "%n%nDesign & Material Notes:%n";

  private WallInstructionBuilder() {}

  static String build(ShedParameters params, ShedCalculationResult calc) {
    WallHeightSpec ws = calc.wallHeightSpec();
    TimberFramePlan wallTimber = calc.wallTimberPlan();
    SheetMaterialPlan wallSheath = calc.wallSheathingPlan();
    boolean doubleDoor = params.isDoubleDoor();
    int roughW = WallPlanCalculator.doorRoughWidthMm(params);
    int headerMm = roughW + 2 * calc.wallStudSection().thicknessMm();
    String windowLocation = WallFrameSpec.describeWindowPlacement(params);

    String doorNote = buildDoorNote(params, doubleDoor, roughW, headerMm);
    String windowStepNote =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                " Frame %d x 600x600mm window opening(s) on %s with header, sill, and cripple"
                    + " studs. Build timber frames with 15 deg sloped drip sill, glazing"
                    + " beads/silicone, top flashing, and wrap breather membrane into reveals.",
                calc.windowCount(),
                windowLocation)
            : " See the 4 wall frames plus door and optional window frame blueprints below.";
    String windowSummaryNote =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                "- Windows: %d x 600x600mm glazed shed window unit(s) (%s) deducted from wall"
                    + " sheathing/cladding area.%n",
                calc.windowCount(),
                windowLocation)
            : "- Windows: Windowless design (no window openings framed).%n";

    String overviewText;
    String frameStep;
    String wallHeightNote;
    if (params.isFlatRoof()) {
      String fallAxis = params.isFlatRoofAlongLength() ? "length" : "width";
      double fallSpan =
          params.isFlatRoofAlongLength() ? params.lengthMeters() : params.widthMeters();
      double runWall =
          params.isFlatRoofAlongLength() ? params.widthMeters() : params.lengthMeters();
      overviewText =
          String.format(
              Locale.ROOT,
              "Construct four framed walls for the %.1fm x %.1fm %s shed using %s at %dmm centres."
                  + " One %.1fm wall is built taller (%.2fm / %dmm) than the opposite low wall"
                  + " (%.2fm / %dmm) to achieve the calculated %.1f deg drainage fall across the"
                  + " %.1fm %s.",
              params.widthMeters(),
              params.lengthMeters(),
              params.roofType(),
              calc.wallStudSection().displayLabel(),
              params.studSpacingMm(),
              runWall,
              ws.highWallHeightMm() / 1000.0,
              ws.highWallHeightMm(),
              ws.lowWallHeightMm() / 1000.0,
              ws.lowWallHeightMm(),
              calc.roofPitchDegrees(),
              fallSpan,
              fallAxis);
      frameStep =
          String.format(
              Locale.ROOT,
              "Build tall wall with %dmm studs (%.2fm) and low wall with %dmm studs (%.2fm). Build"
                  + " both %.1fm tapered walls with %.1f deg raked top plates (~%dmm step/bay)."
                  + " %s%s",
              ws.highStudCutMm(),
              ws.highWallHeightMm() / 1000.0,
              ws.lowStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              fallSpan,
              calc.roofPitchDegrees(),
              ws.taperedStepPerBayMm(),
              doorNote,
              windowStepNote);
      wallHeightNote =
          String.format(
              Locale.ROOT,
              "- Flat-roof fall (%s): High %.2fm (%dmm studs), Low %.2fm (%dmm studs), diff"
                  + " %dmm.%n%s",
              fallAxis,
              ws.highWallHeightMm() / 1000.0,
              ws.highStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              ws.lowStudCutMm(),
              ws.highWallHeightMm() - ws.lowWallHeightMm(),
              windowSummaryNote);
    } else if (ws.monoPitch()) {
      overviewText =
          String.format(
              Locale.ROOT,
              "Construct four framed walls for the %.1fm x %.1fm %s shed using %s at %dmm centres."
                  + " One long (%.1fm) wall MUST be built taller (%.2fm / %dmm) than the opposite"
                  + " low eaves wall (%.2fm / %dmm) to create the %.1f deg roof slope.",
              params.widthMeters(),
              params.lengthMeters(),
              params.roofType(),
              calc.wallStudSection().displayLabel(),
              params.studSpacingMm(),
              params.lengthMeters(),
              ws.highWallHeightMm() / 1000.0,
              ws.highWallHeightMm(),
              ws.lowWallHeightMm() / 1000.0,
              ws.lowWallHeightMm(),
              calc.roofPitchDegrees());
      frameStep =
          String.format(
              Locale.ROOT,
              "Build tall wall with %dmm studs (%.2fm) and opposite low eaves wall with %dmm studs"
                  + " (%.2fm). Build both %.1fm end walls with %.1f deg raked top plates (~%dmm"
                  + " step/bay). %s%s",
              ws.highStudCutMm(),
              ws.highWallHeightMm() / 1000.0,
              ws.lowStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              params.widthMeters(),
              calc.roofPitchDegrees(),
              ws.taperedStepPerBayMm(),
              doorNote,
              windowStepNote);
      wallHeightNote =
          String.format(
              Locale.ROOT,
              "- Pent/Lean-To heights: High %.2fm (%dmm studs), Low %.2fm (%dmm studs), diff"
                  + " %dmm.%n%s",
              ws.highWallHeightMm() / 1000.0,
              ws.highStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              ws.lowStudCutMm(),
              ws.highWallHeightMm() - ws.lowWallHeightMm(),
              windowSummaryNote);
    } else {
      overviewText =
          String.format(
              Locale.ROOT,
              "Construct and sheath four uniform-height framed walls (%.1fm x %.1fm x %.1fm) using"
                  + " %s timber at %dmm centres, clad internally in 9mm OSB3 for racking strength.",
              params.widthMeters(),
              params.lengthMeters(),
              params.heightMeters(),
              calc.wallStudSection().displayLabel(),
              params.studSpacingMm());
      frameStep =
          String.format(
              Locale.ROOT,
              "Build all four walls flat using %dmm studs (%.2fm eaves). %s Use doubled king/jack"
                  + " studs and a horizontal lintel header.%s",
              ws.lowStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              doorNote,
              windowStepNote);
      wallHeightNote = windowSummaryNote;
    }

    String doorLeafStep = buildDoorLeafStep(doubleDoor, params.isStableDoor());

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "%s"
            + STEPS_HEADING
            + "1. Cut sole/double top plates, %d studs, and %d mid-height noggins (%dmm; %d from"
            + " offcuts, %d new) from %s (%dm ordered).%n"
            + "2. %s%n"
            + "3. Stand first two corner walls upright with temporary diagonal braces, plumb both"
            + " faces, screw sole plates into floor joists, then tie all corners with the"
            + " overlapping top plate. Cut sole plate flush across the doorway only AFTER"
            + " bracing.%n"
            + "4. %s%n"
            + "5. Fix %d x 9mm OSB3 sheathing sheets (2440x1220mm) with 3mm expansion gaps (150mm"
            + " edge / 300mm field spacing)."
            + NOTES_HEADING
            + "%s"
            + "- Wall timber stock: %s | cut: %.2fm | offcuts reused: %.2fm | waste: %.2fm"
            + " (%.1f%%).%n"
            + "- Wall sheathing: %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 /"
            + " %.1f%%).",
        overviewText,
        calc.wallStudCount(),
        wallTimber.totalNogginsRequired(),
        wallTimber.nogginLengthMm(),
        wallTimber.nogginsFromOffcuts(),
        wallTimber.nogginsFromNewStock(),
        calc.wallStudSection().displayLabel(),
        calc.wallTimberLinearMeters(),
        frameStep,
        doorLeafStep,
        calc.osb9WallSheets(),
        wallHeightNote,
        wallTimber.formatStockSummary(),
        wallTimber.totalCutLengthM(),
        wallTimber.reusableOffcutM(),
        wallTimber.wasteMeters(),
        wallTimber.wastePercent(),
        wallSheath.sheetsRequired(),
        wallSheath.purchasedAreaM2(),
        wallSheath.netCoveredAreaM2(),
        wallSheath.wasteAreaM2(),
        wallSheath.wastePercent());
  }

  private static String buildDoorNote(
      ShedParameters params, boolean doubleDoor, int roughW, int headerMm) {
    String label = doubleDoor ? "double doorway" : "doorway";
    String headerNote =
        doubleDoor ? " (2x " + headerMm + "mm lintel on edge)" : " (" + headerMm + "mm header)";
    if (params.isFrontOnLengthWall()) {
      return String.format(
          Locale.ROOT,
          "Front elevation is the %.1fm length wall; frame the %s (%dx1900mm)%s on the %s wall.",
          params.lengthMeters(),
          label,
          roughW,
          headerNote,
          params.doorPlacement());
    }
    return String.format(
        Locale.ROOT,
        "Frame the %s (%dx1900mm)%s on the %s wall.",
        label,
        roughW,
        headerNote,
        params.doorPlacement());
  }

  private static String buildDoorLeafStep(boolean doubleDoor, boolean stableDoor) {
    if (doubleDoor) {
      return "Build twin ledged-and-braced door leaves (~740x1885mm each) from vertical T&G boards,"
          + " 3 horizontal ledges, and mirrored diagonal Z-braces sloping UP from outer bottom"
          + " hinge corners toward the top centre meeting stile. Fit heavy T-hinges, central"
          + " overlapping cover strip, top/bottom shoot bolts on passive leaf, and padbolt.";
    }
    if (stableDoor) {
      return "Build the split stable (Dutch) door as two independent leaves (~834x940mm each) from"
          + " vertical T&G boards with 2 horizontal ledges and 1 upward diagonal brace per leaf."
          + " Fit a chamfered weather drip bar along the upper leaf bottom edge, 4 T-hinges, dual"
          + " latches, and an internal slide bolt uniting both halves.";
    }
    return "Build the ledged-and-braced door leaf (~834x1885mm, 3mm perimeter gap) from vertical"
        + " T&G boards, 3 horizontal ledges, and diagonal Z-braces sloping UP from the bottom"
        + " hinge corner to the top latch corner so load transfers into hinges. Hang on 3"
        + " T-hinges with Brenton padbolt.";
  }
}
