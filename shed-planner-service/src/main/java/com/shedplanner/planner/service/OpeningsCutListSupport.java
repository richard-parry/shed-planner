package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.List;

/** Adds Stage 3 door rough opening, door leaf/pre-hung unit, and window frame cut-list entries. */
final class OpeningsCutListSupport {

  private static final String STAGE_WALLS = "Stage 3: Walls";
  private static final String FULL_STOCK_LABEL = "Standard stock lengths";
  private static final String MILLIMETRE_UNIT = "mm";

  private OpeningsCutListSupport() {}

  /**
   * Appends Stage 3 cut-list items for doors, door framing, and (when present) windows.
   *
   * <p>Computes door jack stud length (clamped to {@code ws.lowStudCutMm()}), header length ({@code
   * roughWidth + 2 * studThickness}), and jack count (4 for full-opening bi-folds, 2 otherwise).
   * Adds {@link CutListItemDto} entries for door jack studs, door header/lintel, the door unit/leaf
   * via {@link #buildDoorUnitOrLeafItem(ShedDoorType)}, and delegates to {@link
   * #addWindowItems(List, ShedParameters, ShedCalculationResult, String, int)} when {@code
   * calc.windowCount() > 0}.
   *
   * @param items mutable Stage 3 cut-list collection to populate
   * @param params shed parameters specifying door and window types and placements
   * @param calc calculation results supplying window count
   * @param studLabel timber section label used for framing members
   * @param studThickness thickness of wall studs in millimetres for header length allowance
   * @param ws wall height specification supplying low-stud cut length
   */
  static void addItems(
      List<CutListItemDto> items,
      ShedParameters params,
      ShedCalculationResult calc,
      String studLabel,
      int studThickness,
      WallHeightSpec ws) {
    ShedDoorType dt = params.parsedDoorType();
    int jackLen = Math.min(dt.roughHeightMm(), ws.lowStudCutMm());
    int doorRoughWidth = dt.roughWidthMm();
    int headerLen = doorRoughWidth + 2 * studThickness;
    int jackCount = dt.isFullOpeningBiFold() ? 4 : 2;
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Door Jack Studs",
            studLabel,
            jackCount,
            jackLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Supports door lintel header on " + params.doorPlacement() + doorWidthNote(dt)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Door Header / Lintel",
            studLabel,
            dt.isWideOpening() ? 2 : 1,
            headerLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            headerNotes(dt, headerLen)));
    items.add(buildDoorUnitOrLeafItem(dt));
    if (calc.windowCount() > 0) {
      addWindowItems(items, params, calc, studLabel, studThickness);
    }
  }

  /**
   * Appends Stage 3 cut-list entries for window rough framing and window units.
   *
   * <p>Computes window header/sill lengths from {@link ShedWindowType#roughOpeningSizeMm()} and
   * adds entries for window headers &amp; sills (2 per window), window trimmer studs (2 per
   * window), and either a pre-hung uPVC unit or a treated timber frame with 15-degree drip sill and
   * glazing beads depending on {@code winType.isUpvc()}.
   *
   * @param items mutable cut-list collection to append window entries to
   * @param params shed parameters providing window type and placement description
   * @param calc calculation result providing total window count
   * @param studLabel timber section label for headers, sills, and trimmer studs
   * @param studThickness wall stud thickness in millimetres
   */
  private static void addWindowItems(
      List<CutListItemDto> items,
      ShedParameters params,
      ShedCalculationResult calc,
      String studLabel,
      int studThickness) {
    ShedWindowType winType = params.openingsConfig().windowType();
    int winSize = winType.roughOpeningSizeMm();
    int winHeaderLen = winSize + 2 * studThickness;
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Window Headers & Sills",
            studLabel,
            calc.windowCount() * 2,
            winHeaderLen + "mm / " + winSize + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Frames "
                + calc.windowCount()
                + "x "
                + winSize
                + "x"
                + winSize
                + "mm "
                + winType.label()
                + " window opening(s) on "
                + WallFrameSpec.describeWindowPlacement(params)
                + "."));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Window Trimmer Studs",
            studLabel,
            calc.windowCount() * 2,
            winSize + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Vertical side trimmers for window opening(s)."));
    if (winType.isUpvc()) {
      items.add(
          new CutListItemDto(
              STAGE_WALLS,
              "Pre-Hung uPVC Window Frame & Cill",
              winType.label() + " uPVC Double-Glazed Unit",
              calc.windowCount(),
              "600x600mm unit in 620x620mm opening",
              "Pre-hung factory unit + uPVC fixings kit",
              "Bridge packers, low-expansion foam, neutral-cure silicone, toe-and-heel glazing."));
    } else {
      items.add(
          new CutListItemDto(
              STAGE_WALLS,
              "Window Timber Frame & Drip Sill",
              "45x70mm Treated Frame + Glazing Beads",
              calc.windowCount(),
              "600x600mm (sloped sill + jambs + beads)",
              FULL_STOCK_LABEL,
              "15° outward drip sill fall, bedding silicone, top flashing & glazing beads."));
    }
  }

  /**
   * Formats a parenthetical width/type note for the Door Jack Studs cut-list description.
   *
   * <p>Tailors the suffix for full-opening bi-fold doors (noting 2 jacks per side), double or
   * French doors, uPVC single doors (+20mm rough allowance), stable doors, or standard single
   * doors.
   *
   * @param dt parsed door type enum
   * @return parenthetical description suffix including trailing period
   */
  private static String doorWidthNote(ShedDoorType dt) {
    if (dt.isFullOpeningBiFold()) {
      return " (" + dt.roughWidthMm() + "mm bi-fold opening; 2 jacks per side).";
    }
    if (dt == ShedDoorType.DOUBLE || dt.isFrenchDoor()) {
      return " (" + dt.roughWidthMm() + "mm double doorway).";
    }
    if (dt == ShedDoorType.UPVC_SINGLE) {
      return " (" + dt.roughWidthMm() + "mm uPVC rough opening, +20mm allowance).";
    }
    return dt == ShedDoorType.STABLE ? " (850mm stable doorway)." : " (approx. 850mm opening).";
  }

  /**
   * Generates structural notes for the Door Header / Lintel cut-list entry.
   *
   * <p>Specifies heavy doubled structural lintels for full-opening bi-fold tracks, doubled lintels
   * on edge for wide openings, or standard doubled headers for single doors.
   *
   * @param dt parsed door type enum
   * @param headerLen computed header length in millimetres
   * @return concise structural note for the lintel item
   */
  private static String headerNotes(ShedDoorType dt, int headerLen) {
    if (dt.isFullOpeningBiFold()) {
      return "Heavy doubled structural lintel (2x "
          + headerLen
          + "mm, 47x175–200mm recommended) for bi-fold track rigidity.";
    }
    if (dt.isWideOpening()) {
      return "Doubled lintel on edge across " + dt.roughWidthMm() + "mm doorway.";
    }
    return "Doubled header over rough doorway opening.";
  }

  /**
   * Builds the cut-list entry representing either a pre-hung door unit or site-built door leaves.
   *
   * <p>Returns a pre-hung door unit &amp; cill entry with uPVC or timber installation notes when
   * {@link ShedDoorType#isPreHungUnit()} is {@code true}; otherwise emits ledge and Z-brace timber
   * requirements for double (10 pieces), stable split-leaf (7 pieces), or single ledged doors (5
   * pieces).
   *
   * @param dt parsed door type enum
   * @return {@link CutListItemDto} describing the door unit or framing components
   */
  private static CutListItemDto buildDoorUnitOrLeafItem(ShedDoorType dt) {
    if (dt.isPreHungUnit()) {
      String notes =
          dt.isUpvc()
              ? "Bed cill on neutral silicone, packers behind screws, low-expansion foam,"
                  + " toe-and-heel glaze."
              : "Plumb pre-hung frame in opening, shim hinges, seal exterior & paint/stain.";
      return new CutListItemDto(
          STAGE_WALLS,
          "Pre-Hung Door Unit & Cill",
          dt.label(),
          1,
          dt.roughWidthMm() + "x" + dt.roughHeightMm() + "mm rough opening",
          "Pre-hung factory unit",
          notes);
    }
    if (dt == ShedDoorType.DOUBLE) {
      return new CutListItemDto(
          STAGE_WALLS,
          "Door Ledges & Z-Braces",
          "22x100mm Treated PAR / Framing",
          10,
          "~700mm ledges + ~950mm braces (2 leaves)",
          FULL_STOCK_LABEL,
          "3 ledges + 2 diagonal braces per leaf; slope Z-braces UP from bottom hinge corner.");
    }
    if (dt == ShedDoorType.STABLE) {
      return new CutListItemDto(
          STAGE_WALLS,
          "Stable Door Split Ledges & Z-Braces",
          "22x100mm Treated PAR / Framing",
          7,
          "~790mm ledges (4) + ~950mm braces (2) + weather rail",
          FULL_STOCK_LABEL,
          "Upper & lower split leaves with sloped weather drip rail at mid-height.");
    }
    return new CutListItemDto(
        STAGE_WALLS,
        "Door Ledges & Z-Braces",
        "22x100mm Treated PAR / Framing",
        5,
        "~790mm ledges + ~980mm braces",
        FULL_STOCK_LABEL,
        "3 ledges + 2 diagonal braces per leaf; slope Z-braces UP from bottom hinge corner.");
  }
}
