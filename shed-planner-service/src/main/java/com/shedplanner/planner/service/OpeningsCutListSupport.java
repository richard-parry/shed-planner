package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.List;

/** Adds Stage 3 door rough opening, door leaf framing, and window frame cut-list entries. */
final class OpeningsCutListSupport {

  private static final int DOOR_ROUGH_HEIGHT_MM = 1900;
  private static final String STAGE_WALLS = "Stage 3: Walls";
  private static final String FULL_STOCK_LABEL = "Standard stock lengths";
  private static final String MILLIMETRE_UNIT = "mm";

  private OpeningsCutListSupport() {}

  static void addItems(
      List<CutListItemDto> items,
      ShedParameters params,
      ShedCalculationResult calc,
      String studLabel,
      int studThickness,
      WallHeightSpec ws) {
    int jackLen = Math.min(DOOR_ROUGH_HEIGHT_MM, ws.lowStudCutMm());
    boolean doubleDoor = params.isDoubleDoor();
    boolean stableDoor = params.isStableDoor();
    int doorRoughWidth = WallPlanCalculator.doorRoughWidthMm(params);
    int headerLen = doorRoughWidth + 2 * studThickness;
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Door Jack Studs",
            studLabel,
            2,
            jackLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Supports door lintel header on "
                + params.doorPlacement()
                + doorWidthNote(doubleDoor, stableDoor)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Door Header / Lintel",
            studLabel,
            doubleDoor ? 2 : 1,
            headerLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            doubleDoor
                ? "Doubled lintel on edge across 1500mm double doorway."
                : "Doubled header over rough doorway opening."));
    items.add(buildDoorLeafItem(doubleDoor, stableDoor));
    if (calc.windowCount() > 0) {
      ShedWindowType winType = params.openingsConfig().windowType();
      int winHeaderLen = WallPlanCalculator.WINDOW_OPENING_WIDTH_MM + 2 * studThickness;
      items.add(
          new CutListItemDto(
              STAGE_WALLS,
              "Window Headers & Sills",
              studLabel,
              calc.windowCount() * 2,
              winHeaderLen + "mm / " + WallPlanCalculator.WINDOW_OPENING_WIDTH_MM + MILLIMETRE_UNIT,
              FULL_STOCK_LABEL,
              "Frames "
                  + calc.windowCount()
                  + "x 600x600mm "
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
              WallPlanCalculator.WINDOW_OPENING_HEIGHT_MM + MILLIMETRE_UNIT,
              FULL_STOCK_LABEL,
              "Vertical side trimmers for window opening(s)."));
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

  private static String doorWidthNote(boolean doubleDoor, boolean stableDoor) {
    if (doubleDoor) {
      return " (1500mm double doorway).";
    }
    return stableDoor ? " (850mm stable doorway)." : " (approx. 850mm opening).";
  }

  private static CutListItemDto buildDoorLeafItem(boolean doubleDoor, boolean stableDoor) {
    if (doubleDoor) {
      return new CutListItemDto(
          STAGE_WALLS,
          "Door Ledges & Z-Braces",
          "22x100mm Treated PAR / Framing",
          10,
          "~700mm ledges + ~950mm braces (2 leaves)",
          FULL_STOCK_LABEL,
          "3 ledges + 2 diagonal braces per leaf; slope Z-braces UP from bottom hinge corner.");
    }
    if (stableDoor) {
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
