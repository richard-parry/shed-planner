package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.StockRunSplitter.formatRunPieces;
import static com.shedplanner.planner.service.StockRunSplitter.splitRunToStock;

import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Produces an itemized cut list covering framing timber, noggins, sheathing, and rafters. */
final class CutListCalculator {

  private static final int DOOR_ROUGH_HEIGHT_MM = 1900;
  private static final int DOOR_ROUGH_WIDTH_MM = 850;
  private static final String STAGE_BASE = "Stage 1: Base";
  private static final String STAGE_FLOOR = "Stage 2: Floor";
  private static final String STAGE_WALLS = "Stage 3: Walls";
  private static final String STAGE_ROOF = "Stage 4: Roof";
  private static final String FULL_STOCK_LABEL = "Standard stock lengths";
  private static final String MILLIMETRE_UNIT = "mm";

  private CutListCalculator() {}

  static List<CutListItemDto> buildCutList(ShedParameters params, ShedCalculationResult calc) {
    List<CutListItemDto> items = new ArrayList<>();
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int lengthMm = (int) Math.round(params.lengthMeters() * 1000.0);

    addBaseCutListItems(items, params, calc, lengthMm);
    addFloorCutListItems(items, calc, widthMm, lengthMm);
    addWallCutListItems(items, params, calc, widthMm, lengthMm);
    addRoofCutListItems(items, params, calc, widthMm);
    return List.copyOf(items);
  }

  private static void addBaseCutListItems(
      List<CutListItemDto> items, ShedParameters params, ShedCalculationResult calc, int lengthMm) {
    if (params.usesQuickJack() && calc.quickJackSpec() != null) {
      ShedCalculationResult.QuickJackSpec spec = calc.quickJackSpec();
      items.add(
          new CutListItemDto(
              STAGE_BASE,
              "QuickJack Pro Screw Piles & Base Plates",
              spec.basePlateLabel(),
              spec.totalJacks(),
              spec.basePlateSizeMm() + "mm (" + spec.basePlateSizeInches() + "in) plate",
              "Shed Base Kits",
              String.format(
                  Locale.ROOT,
                  "Est. total load %.0f kg (~%.0f kg/jack vs %d kg plate rating).",
                  spec.estimatedTotalLoadKg(),
                  spec.loadPerJackKg(),
                  spec.maxLoadPerJackKg())));
      items.add(
          new CutListItemDto(
              STAGE_BASE,
              "QuickJack Pro Steel Frame Brackets",
              "Zinc-Plated 4mm Steel Brackets",
              spec.totalJacks(),
              spec.cornerBrackets()
                  + " Corner / "
                  + spec.tBrackets()
                  + " T / "
                  + spec.crossBrackets()
                  + " Cross",
              "Shed Base Kits",
              "Bolts directly to 47mm (2in) C24 floor framing."));
      return;
    }
    if (params.isSolidBase() || calc.activeBearerRows() <= 0) {
      return;
    }
    items.add(
        new CutListItemDto(
            STAGE_BASE,
            "Bearer Beams",
            "100x100mm Treated Timber",
            calc.activeBearerRows(),
            formatRunPieces(splitRunToStock(lengthMm)),
            calc.bearerTimberPlan().formatStockSummary(),
            "Full-length runs over supports; reuse offcuts as packing blocks."));
  }

  private static void addFloorCutListItems(
      List<CutListItemDto> items, ShedCalculationResult calc, int widthMm, int lengthMm) {
    String floorTimber = calc.selectedFloorOption().section().displayLabel();
    int joistThickness = calc.selectedFloorOption().section().thicknessMm();
    int internalJoistLen = Math.max(100, widthMm - 2 * joistThickness);
    TimberFramePlan plan = calc.floorTimberPlan();

    items.add(
        new CutListItemDto(
            STAGE_FLOOR,
            "Rim Joists",
            floorTimber,
            2,
            formatRunPieces(splitRunToStock(lengthMm)),
            plan.formatStockSummary(),
            "Outer perimeter bearers parallel to shed length."));
    items.add(
        new CutListItemDto(
            STAGE_FLOOR,
            "Internal Floor Joists",
            floorTimber,
            calc.floorJoistCount(),
            internalJoistLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Fix flush on joist hangers; brush end-grain preservative."));
    items.add(
        new CutListItemDto(
            STAGE_FLOOR,
            "Floor Noggins",
            floorTimber,
            plan.totalNogginsRequired(),
            plan.nogginLengthMm() + MILLIMETRE_UNIT,
            formatNogginSource(plan),
            "Stagger mid-span between joists to prevent twist."));

    SheetMaterialPlan deck = calc.floorDeckPlan();
    items.add(
        new CutListItemDto(
            STAGE_FLOOR,
            "Floor Decking",
            deck.materialLabel(),
            deck.sheetsRequired(),
            deck.sheetLengthMm() + "x" + deck.sheetWidthMm() + MILLIMETRE_UNIT,
            String.format(
                Locale.ROOT, "%.1f%% waste (%.2f m2)", deck.wastePercent(), deck.wasteAreaM2()),
            deck.layoutSummary()));
  }

  private static void addWallCutListItems(
      List<CutListItemDto> items,
      ShedParameters params,
      ShedCalculationResult calc,
      int widthMm,
      int lengthMm) {
    String studLabel = calc.wallStudSection().displayLabel();
    int studThickness = calc.wallStudSection().thicknessMm();
    int studDepth = calc.wallStudSection().depthMm();
    double spacingM = params.studSpacingMm() / 1000.0;
    WallHeightSpec ws = calc.wallHeightSpec();
    TimberFramePlan plan = calc.wallTimberPlan();

    int lengthWallStuds = (int) Math.ceil(params.lengthMeters() / spacingM) + 1;
    int widthWallStuds = (int) Math.ceil(params.widthMeters() / spacingM) + 1;
    int endInnerWidth = Math.max(100, widthMm - 2 * studDepth);

    if (ws.monoPitch() && ws.slopeAlongLength()) {
      addMonoPitchAlongLengthWallItems(
          items, calc, studLabel, lengthWallStuds, widthWallStuds, endInnerWidth, lengthMm);
    } else {
      items.add(
          new CutListItemDto(
              STAGE_WALLS,
              "Long Wall Plates (Sole + Double Top)",
              studLabel,
              6,
              formatRunPieces(splitRunToStock(lengthMm)),
              plan.formatStockSummary(),
              "3 plates each on front & back length walls."));

      if (ws.monoPitch()) {
        addMonoPitchWallItems(
            items, calc, studLabel, lengthWallStuds, widthWallStuds, endInnerWidth);
      } else {
        items.add(
            new CutListItemDto(
                STAGE_WALLS,
                "End Wall Plates (Sole + Double Top)",
                studLabel,
                6,
                formatRunPieces(splitRunToStock(endInnerWidth)),
                FULL_STOCK_LABEL,
                "3 plates each on left & right end walls."));
        items.add(
            new CutListItemDto(
                STAGE_WALLS,
                "Wall Studs",
                studLabel,
                (lengthWallStuds + widthWallStuds) * 2,
                ws.lowStudCutMm() + MILLIMETRE_UNIT,
                FULL_STOCK_LABEL,
                String.format(
                    Locale.ROOT,
                    "All 4 walls built to %.2fm eaves height.",
                    ws.lowWallHeightMm() / 1000.0)));
      }
    }

    int jackLen = Math.min(DOOR_ROUGH_HEIGHT_MM, ws.lowStudCutMm());
    int headerLen = DOOR_ROUGH_WIDTH_MM + 2 * studThickness;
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
                + " (approx. 850mm opening)."));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Door Header / Lintel",
            studLabel,
            1,
            headerLen + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "Doubled header over rough doorway opening."));
    if (calc.windowCount() > 0) {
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
                  + "x 600x600mm glazed window opening(s) on "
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
    }
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Wall Noggins",
            studLabel,
            plan.totalNogginsRequired(),
            plan.nogginLengthMm() + MILLIMETRE_UNIT,
            formatNogginSource(plan),
            "Mid-height horizontal blocking between studs."));

    SheetMaterialPlan wallSheath = calc.wallSheathingPlan();
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Wall Sheathing",
            wallSheath.materialLabel(),
            wallSheath.sheetsRequired(),
            wallSheath.sheetLengthMm() + "x" + wallSheath.sheetWidthMm() + MILLIMETRE_UNIT,
            String.format(
                Locale.ROOT,
                "%.1f%% waste (%.2f m2)",
                wallSheath.wastePercent(),
                wallSheath.wasteAreaM2()),
            wallSheath.offcutReuseNote()));
  }

  private static void addMonoPitchAlongLengthWallItems(
      List<CutListItemDto> items,
      ShedCalculationResult calc,
      String studLabel,
      int lengthWallStuds,
      int widthWallStuds,
      int endInnerWidth,
      int lengthMm) {
    WallHeightSpec ws = calc.wallHeightSpec();
    int rakedPlateMm =
        (int) Math.round(lengthMm / Math.cos(Math.toRadians(calc.roofPitchDegrees())));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "End Wall Plates (Sole + Double Top)",
            studLabel,
            6,
            formatRunPieces(splitRunToStock(endInnerWidth)),
            calc.wallTimberPlan().formatStockSummary(),
            "3 plates each on high and low width walls."));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Long Wall Sole Plates",
            studLabel,
            2,
            formatRunPieces(splitRunToStock(lengthMm)),
            FULL_STOCK_LABEL,
            "Level sole plates for both tapered length walls."));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Long Wall Raked Top Plates",
            studLabel,
            4,
            formatRunPieces(splitRunToStock(rakedPlateMm)),
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Mitre ends at %.1f deg to slope from high to low end wall.",
                calc.roofPitchDegrees())));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "High End Wall Studs (Tall Side)",
            studLabel,
            widthWallStuds,
            ws.highStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Builds %.2fm tall end wall for flat-roof fall.",
                ws.highWallHeightMm() / 1000.0)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Low End Wall Studs",
            studLabel,
            widthWallStuds,
            ws.lowStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Builds %.2fm low end wall opposite high end.",
                ws.lowWallHeightMm() / 1000.0)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Tapered Side Wall Studs",
            studLabel,
            lengthWallStuds * 2,
            ws.lowStudCutMm() + "–" + ws.highStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "2 long walls; step down ~%dmm per bay, bevel tops %.1f deg.",
                ws.taperedStepPerBayMm(),
                calc.roofPitchDegrees())));
  }

  private static void addMonoPitchWallItems(
      List<CutListItemDto> items,
      ShedCalculationResult calc,
      String studLabel,
      int lengthWallStuds,
      int widthWallStuds,
      int endInnerWidth) {
    WallHeightSpec ws = calc.wallHeightSpec();
    int rakedPlateMm =
        (int) Math.round(endInnerWidth / Math.cos(Math.toRadians(calc.roofPitchDegrees())));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "End Wall Sole Plates",
            studLabel,
            2,
            formatRunPieces(splitRunToStock(endInnerWidth)),
            FULL_STOCK_LABEL,
            "Level sole plates for both tapered width walls."));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "End Wall Raked Top Plates",
            studLabel,
            4,
            formatRunPieces(splitRunToStock(rakedPlateMm)),
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Mitre ends at %.1f deg to slope from high to low wall.",
                calc.roofPitchDegrees())));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "High Wall Studs (Tall Side)",
            studLabel,
            lengthWallStuds,
            ws.highStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Builds %.2fm tall wall to form roof fall.",
                ws.highWallHeightMm() / 1000.0)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Low Eaves Wall Studs",
            studLabel,
            lengthWallStuds,
            ws.lowStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "Builds %.2fm low eaves wall opposite high wall.",
                ws.lowWallHeightMm() / 1000.0)));
    items.add(
        new CutListItemDto(
            STAGE_WALLS,
            "Tapered End Wall Studs",
            studLabel,
            widthWallStuds * 2,
            ws.lowStudCutMm() + "–" + ws.highStudCutMm() + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            String.format(
                Locale.ROOT,
                "2 end walls; step down ~%dmm per bay, bevel tops %.1f deg.",
                ws.taperedStepPerBayMm(),
                calc.roofPitchDegrees())));
  }

  private static void addRoofCutListItems(
      List<CutListItemDto> items, ShedParameters params, ShedCalculationResult calc, int widthMm) {
    String rafterLabel = calc.rafterSection().displayLabel();
    TimberFramePlan plan = calc.roofTimberPlan();
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    String birdsmouthNote =
        String.format(
            Locale.ROOT,
            "%d birdsmouth(s)/rafter: %dmm from end, %.1f deg seat / %.1f deg plumb, %dmm deep (%dmm vertical x %dmm seat).",
            bm.cutsPerRafter(),
            bm.distanceFromEndMm(),
            bm.seatCutAngleDeg(),
            bm.plumbCutAngleDeg(),
            bm.perpendicularDepthMm(),
            bm.plumbCutDepthMm(),
            bm.seatCutLengthMm());

    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    int rafterCutMm = (int) Math.round(calc.rafterCutLengthM() * 1000.0);
    int roofLenMm = (int) Math.round(calc.roofLengthM() * 1000.0);

    if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      addGambrelRoofItems(
          items, calc, rafterLabel, rafterCutMm, roofLenMm, widthMm, birdsmouthNote);
    } else if (params.isFlatRoof()) {
      String axisLabel = params.isFlatRoofAlongLength() ? "length" : "width";
      double spanM = params.isFlatRoofAlongLength() ? params.lengthMeters() : params.widthMeters();
      items.add(
          new CutListItemDto(
              STAGE_ROOF,
              "Flat Roof Joists",
              rafterLabel,
              calc.rafterMemberCount(),
              rafterCutMm + MILLIMETRE_UNIT,
              plan.formatStockSummary(),
              String.format(
                      Locale.ROOT,
                      "Calculated %.1f deg drainage fall across %.1fm %s. ",
                      calc.roofPitchDegrees(),
                      spanM,
                      axisLabel)
                  + birdsmouthNote));
    } else if (lowerRoof.contains("pent") || lowerRoof.contains("lean")) {
      items.add(
          new CutListItemDto(
              STAGE_ROOF,
              "Mono-Pitch Rafters",
              rafterLabel,
              calc.rafterMemberCount(),
              rafterCutMm + MILLIMETRE_UNIT,
              plan.formatStockSummary(),
              birdsmouthNote));
    } else {
      addApexRoofItems(items, calc, rafterLabel, rafterCutMm, roofLenMm, widthMm, birdsmouthNote);
    }

    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Eaves / Plate Blocking Noggins",
            rafterLabel,
            plan.totalNogginsRequired(),
            plan.nogginLengthMm() + MILLIMETRE_UNIT,
            formatNogginSource(plan),
            "Solid blocking between rafters over wall plates."));

    SheetMaterialPlan roofSheath = calc.roofSheathingPlan();
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Roof Decking",
            roofSheath.materialLabel(),
            roofSheath.sheetsRequired(),
            roofSheath.sheetLengthMm() + "x" + roofSheath.sheetWidthMm() + MILLIMETRE_UNIT,
            String.format(
                Locale.ROOT,
                "%.1f%% waste (%.2f m2)",
                roofSheath.wastePercent(),
                roofSheath.wasteAreaM2()),
            roofSheath.layoutSummary()));
  }

  private static void addGambrelRoofItems(
      List<CutListItemDto> items,
      ShedCalculationResult calc,
      String rafterLabel,
      int rafterCutMm,
      int roofLenMm,
      int widthMm,
      String birdsmouthNote) {
    int upperCutMm = (int) Math.round(calc.secondaryRafterLengthM() * 1000.0);
    int pairs = calc.rafterMemberCount() / 2;
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Lower Gambrel Rafters",
            rafterLabel,
            calc.rafterMemberCount(),
            rafterCutMm + MILLIMETRE_UNIT,
            calc.roofTimberPlan().formatStockSummary(),
            birdsmouthNote));
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Upper Gambrel Rafters",
            rafterLabel,
            calc.rafterMemberCount(),
            upperCutMm + MILLIMETRE_UNIT,
            FULL_STOCK_LABEL,
            "20 deg upper slope joined to lower rafters with OSB gussets."));
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Ridge Board",
            rafterLabel,
            1,
            formatRunPieces(splitRunToStock(roofLenMm)),
            FULL_STOCK_LABEL,
            "Full roof length incl. 300mm overhangs both ends."));
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Collar Ties",
            rafterLabel,
            Math.max(2, (pairs + 1) / 2),
            formatRunPieces(splitRunToStock((int) Math.round(widthMm * 0.75))),
            FULL_STOCK_LABEL,
            "Prevents spread at knuckle joints."));
  }

  private static void addApexRoofItems(
      List<CutListItemDto> items,
      ShedCalculationResult calc,
      String rafterLabel,
      int rafterCutMm,
      int roofLenMm,
      int widthMm,
      String birdsmouthNote) {
    int pairs = calc.rafterMemberCount() / 2;
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Apex Rafters",
            rafterLabel,
            calc.rafterMemberCount(),
            rafterCutMm + MILLIMETRE_UNIT,
            calc.roofTimberPlan().formatStockSummary(),
            birdsmouthNote));
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Ridge Board",
            rafterLabel,
            1,
            formatRunPieces(splitRunToStock(roofLenMm)),
            FULL_STOCK_LABEL,
            "Full roof length incl. 300mm overhangs both ends."));
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Ceiling / Eaves Ties",
            rafterLabel,
            Math.max(2, (pairs + 1) / 2),
            formatRunPieces(splitRunToStock(widthMm)),
            FULL_STOCK_LABEL,
            "Stops opposing walls spreading under roof load."));
  }

  private static String formatNogginSource(TimberFramePlan plan) {
    if (plan.nogginsFromNewStock() == 0) {
      return plan.nogginsFromOffcuts() + " from offcuts";
    }
    if (plan.nogginsFromOffcuts() == 0) {
      return plan.nogginsFromNewStock() + " from new stock";
    }
    return plan.nogginsFromOffcuts()
        + " from offcuts, "
        + plan.nogginsFromNewStock()
        + " from new stock";
  }
}
