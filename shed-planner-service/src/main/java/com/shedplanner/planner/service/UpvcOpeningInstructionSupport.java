package com.shedplanner.planner.service;

import java.util.Locale;

/**
 * Generates framing and installation guidance for pre-hung uPVC doors/windows, double French doors,
 * and wide bi-fold full-opening doors.
 */
final class UpvcOpeningInstructionSupport {

  private UpvcOpeningInstructionSupport() {}

  /**
   * Builds the wall-framing instruction sentence describing the door structural or rough opening.
   *
   * <p>Used in step-by-step build instructions and BOM notes to specify opening dimensions, wall
   * placement, and required stud/lintel support. Prepends the front-wall length context when {@code
   * params.isFrontOnLengthWall()} is {@code true}, then branches by door family: bi-fold doors
   * specify 4 jack studs and a doubled C24 lintel; French doors specify +20mm allowance with
   * doubled king/jack studs and doubled lintel; other uPVC doors specify +20mm allowance with
   * single header; and traditional timber double/single doors note their doorway and header sizes.
   *
   * @param params shed configuration carrying door placement and front-wall orientation
   * @param dt selected door type
   * @param roughW rough structural opening width in millimetres
   * @param headerMm required header/lintel depth in millimetres
   * @return formatted door opening framing note
   */
  static String buildDoorNote(ShedParameters params, ShedDoorType dt, int roughW, int headerMm) {
    String prefix =
        params.isFrontOnLengthWall()
            ? String.format(
                Locale.ROOT,
                "Front elevation is the %.1fm length wall; frame the ",
                params.lengthMeters())
            : "Frame the ";
    if (dt.isFullOpeningBiFold()) {
      return String.format(
          Locale.ROOT,
          "%s%s structural opening (%dx%dmm) on the %s wall with 4 jack studs (2 per side) and a"
              + " heavy doubled structural C24 lintel (2x %dmm on edge — 47x175–200mm recommended"
              + " to prevent roller-track deflection).",
          prefix,
          dt.label(),
          roughW,
          dt.roughHeightMm(),
          params.doorPlacement(),
          headerMm);
    }
    if (dt.isFrenchDoor()) {
      return String.format(
          Locale.ROOT,
          "%s%s rough opening (%dx%dmm, +20mm allowance) on the %s wall with doubled king/jack"
              + " studs and doubled lintel (2x %dmm on edge).",
          prefix,
          dt.label(),
          roughW,
          dt.roughHeightMm(),
          params.doorPlacement(),
          headerMm);
    }
    if (dt.isUpvc()) {
      return String.format(
          Locale.ROOT,
          "%s%s rough opening (%dx%dmm, +20mm frame allowance) on the %s wall with doubled"
              + " king/jack studs and %dmm header.",
          prefix,
          dt.label(),
          roughW,
          dt.roughHeightMm(),
          params.doorPlacement(),
          headerMm);
    }
    String label = dt == ShedDoorType.DOUBLE ? "double doorway" : "doorway";
    String headerNote =
        dt == ShedDoorType.DOUBLE
            ? " (2x " + headerMm + "mm lintel on edge)"
            : " (" + headerMm + "mm header)";
    return String.format(
        Locale.ROOT,
        "%s%s (%dx%dmm)%s on the %s wall.",
        prefix,
        label,
        roughW,
        dt.roughHeightMm(),
        headerNote,
        params.doorPlacement());
  }

  /**
   * Builds the detailed door fabrication or installation instruction step for the selected door
   * type.
   *
   * <p>Used in the build guide to provide type-specific fitting steps: pre-hung bi-fold, uPVC
   * French, timber French, and uPVC single doors include DPC/membrane wrapping, silicone cill
   * bedding, de-glazing, bridge-packer spacing, toe-and-heel glazing, low-expansion foam, and
   * drainage clearance; traditional double, stable (Dutch), and single ledged-and-braced timber
   * doors detail leaf dimensions, Z-brace orientation, hinges, and latches.
   *
   * @param dt selected {@code ShedDoorType}
   * @return complete installation or carpentry instruction text for the door
   */
  static String buildDoorInstallStep(ShedDoorType dt) {
    if (dt.isFullOpeningBiFold()) {
      return "Install "
          + dt.label()
          + ": verify structural threshold is dead level (<2mm variance) and wrapped in DPC +"
          + " breather membrane. Bed external cill with end caps on low-modulus neutral-cure"
          + " silicone. De-glaze panels, set outer frame square and plumb (equal diagonals within"
          + " 2mm), pack tightly with bridge/glazing packers behind EVERY screw (150mm from corners,"
          + " <=600mm centres), and confirm zero head-track sag. Re-glaze leaves using toe-and-heel"
          + " packing so panels fold smoothly without binding. Seal perimeter with low-expansion"
          + " foam only, external neutral-cure silicone, head drip flashing, and keep drainage slots"
          + " clear.";
    }
    if (dt == ShedDoorType.FRENCH_UPVC) {
      return "Install pre-hung uPVC Double French Doors: lap DPC and breather membrane into reveal,"
          + " check threshold is completely level, and bed cill with end caps on low-modulus"
          + " neutral-cure silicone. De-glaze both sashes, fit frame plumb with equal diagonals"
          + " (<=2mm), pack with bridge packers behind every fixing screw (150mm from corners,"
          + " <=600mm centres), and test multi-point locks before tightening. Re-glaze with"
          + " toe-and-heel packing from bottom hinge corner to opposite top corner so meeting"
          + " stiles stay aligned. Finish with low-expansion polyurethane foam only, neutral-cure"
          + " external silicone, head drip flashing, and unobstructed bottom drainage slots.";
    }
    if (dt == ShedDoorType.FRENCH_TIMBER) {
      return "Install pre-hung glazed timber Double French Doors: ensure threshold is level and"
          + " isolated with DPC, wrap breather membrane into reveal, plumb both jambs carefully"
          + " (equal diagonals within 2mm), shim behind hinge points and screw into jack studs."
          + " Confirm even 3mm perimeter and meeting-stile margin, seal external edges with"
          + " exterior-grade flexible sealant, fit head drip flashing, and protect exposed cut"
          + " timber with exterior stain or paint.";
    }
    if (dt == ShedDoorType.UPVC_SINGLE) {
      return "Install pre-hung uPVC Single Door: lay DPC on level threshold, wrap breather membrane"
          + " into reveal, and bed cill + end caps on low-modulus neutral-cure silicone. De-glaze"
          + " glass panel, plumb outer frame square, place bridge packers behind EVERY fixing screw"
          + " (150mm from corners, <=600mm centres), and test multi-point latch alignment."
          + " Re-glaze using toe-and-heel packing (bottom hinge to top handle corner) to prevent"
          + " door drop. Fill gap with low-expansion foam ONLY (never high-expansion foam), seal"
          + " externally with neutral-cure silicone, fit head drip flashing, and keep drainage slots"
          + " clear.";
    }
    if (dt == ShedDoorType.DOUBLE) {
      return "Build twin ledged-and-braced door leaves (~740x1885mm each) from vertical T&G boards,"
          + " 3 horizontal ledges, and mirrored diagonal Z-braces sloping UP from outer bottom"
          + " hinge corners toward the top centre meeting stile. Fit heavy T-hinges, central"
          + " overlapping cover strip, top/bottom shoot bolts on passive leaf, and padbolt.";
    }
    if (dt == ShedDoorType.STABLE) {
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

  /**
   * Builds the window framing and installation instruction suffix for the build steps.
   *
   * <p>When {@code calc.windowCount() <= 0}, returns a fallback pointer to the wall frame and door
   * blueprints. Otherwise resolves the window type and placement summary via {@code
   * WallFrameSpec.describeWindowPlacement}, emitting either pre-hung uPVC installation guidance
   * (breather membrane, silicone cill bedding, de-glazing, bridge packers, toe-and-heel,
   * low-expansion foam, drainage slots) or 600x600mm traditional timber window carpentry steps.
   *
   * @param params shed configuration carrying window type and placement
   * @param calc calculated shed plan containing total window count
   * @return formatted window framing/installation guidance string
   */
  static String buildWindowStepNote(ShedParameters params, ShedCalculationResult calc) {
    if (calc.windowCount() <= 0) {
      return " See the 4 wall frames plus door and optional window frame blueprints below.";
    }
    ShedWindowType winType = params.openingsConfig().windowType();
    int sizeMm = winType.roughOpeningSizeMm();
    String location = WallFrameSpec.describeWindowPlacement(params);
    if (winType.isUpvc()) {
      return String.format(
          Locale.ROOT,
          " Frame %d x %dx%dmm (+20mm tolerance) uPVC window opening(s) on %s with header, sill,"
              + " and cripple studs. Wrap breather membrane into reveals, bed stub cill + end caps"
              + " on low-modulus neutral-cure silicone, de-glaze unit, fix through frame with"
              + " bridge packers behind every screw (150mm from corners), re-glaze with"
              + " toe-and-heel packing on opening sashes, fill gaps with low-expansion foam ONLY,"
              + " seal externally with neutral-cure silicone, fit head drip flashing, and keep"
              + " bottom drainage slots clear.",
          calc.windowCount(),
          sizeMm,
          sizeMm,
          location);
    }
    return String.format(
        Locale.ROOT,
        " Frame %d x 600x600mm window opening(s) on %s with header, sill, and cripple studs. Build"
            + " timber frames with 15 deg sloped drip sill, glazing beads/silicone, top flashing,"
            + " and wrap breather membrane into reveals.",
        calc.windowCount(),
        location);
  }

  /**
   * Builds the bullet-point window summary line for the project overview or cutting summary.
   *
   * <p>Returns a windowless notice when {@code calc.windowCount() <= 0}, or formats the window
   * count, rough opening dimensions, unit style (pre-hung double-glazed uPVC vs. glazed shed), and
   * placed wall summary from {@code WallFrameSpec.describeWindowPlacement} with a trailing newline
   * format specifier.
   *
   * @param params shed configuration carrying window type and placement
   * @param calc calculated shed plan containing total window count
   * @return format-ready summary line (containing {@code %n}) describing project windows
   */
  static String buildWindowSummaryNote(ShedParameters params, ShedCalculationResult calc) {
    if (calc.windowCount() <= 0) {
      return "- Windows: Windowless design (no window openings framed).%n";
    }
    ShedWindowType winType = params.openingsConfig().windowType();
    int sizeMm = winType.roughOpeningSizeMm();
    String unitLabel =
        winType.isUpvc() ? winType.label() + " pre-hung double-glazed uPVC" : "glazed shed";
    return String.format(
        Locale.ROOT,
        "- Windows: %d x %dx%dmm %s window unit(s) (%s) deducted from wall sheathing/cladding"
            + " area.%n",
        calc.windowCount(),
        sizeMm,
        sizeMm,
        unitLabel,
        WallFrameSpec.describeWindowPlacement(params));
  }
}
