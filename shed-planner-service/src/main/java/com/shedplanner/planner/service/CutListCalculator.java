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

  private static final String STAGE_BASE = "Stage 1: Base";
  private static final String STAGE_FLOOR = "Stage 2: Floor";
  private static final String STAGE_WALLS = "Stage 3: Walls";
  private static final String STAGE_ROOF = "Stage 4: Roof";
  private static final String FULL_STOCK_LABEL = "Standard stock lengths";
  private static final String MILLIMETRE_UNIT = "mm";

  private CutListCalculator() {}

  /**
   * Builds an immutable, stage-ordered timber and sheet cut list for the configured shed plan.
   *
   * <p>Used during plan calculation to present exact cutting lengths, quantities, stock sourcing,
   * and assembly notes for every build stage.
   *
   * <p>Internally, it converts shed width and length to rounded millimetres, delegates base, floor,
   * wall, and roof item generation to stage helpers, conditionally adds counter-battens when
   * vertical cladding is selected, delegates insulation items to {@link InsulationPlanSupport}, and
   * returns an unmodifiable copy.
   *
   * @param params validated shed configuration parameters
   * @param calc computed structural, timber-plan, and area results for the shed
   * @return immutable list of itemized cut-list entries across all applicable build stages
   */
  static List<CutListItemDto> buildCutList(ShedParameters params, ShedCalculationResult calc) {
    List<CutListItemDto> items = new ArrayList<>();
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int lengthMm = (int) Math.round(params.lengthMeters() * 1000.0);

    addBaseCutListItems(items, params, calc, lengthMm);
    addFloorCutListItems(items, calc, widthMm, lengthMm);
    addWallCutListItems(items, params, calc, widthMm, lengthMm);
    addRoofCutListItems(items, params, calc, widthMm);
    if (params.isVerticalCladding()) {
      items.add(
          new CutListItemDto(
              "Stage 5: Cladding",
              "Counter-Batten Grid (Vertical Cladding)",
              "25x38mm Treated Roofing Battens",
              Math.max(4, (int) Math.ceil(calc.netWallAreaM2() * 1.15 / 2.4)),
              "Vertical cavity + horizontal @ 500mm c/c",
              "Standard 2.4m batten lengths",
              "Vertical battens over studs for drainage first, then horizontal fixing battens."));
    }
    InsulationPlanSupport.addCutListItems(items, params, calc);
    return List.copyOf(items);
  }

  /**
   * Appends Stage 1 base foundation cut-list entries for QuickJack or timber bearer bases.
   *
   * <p>Called by {@link #buildCutList} to account for screw piles/brackets or {@code 100x100mm}
   * treated bearers when the shed does not sit directly on a solid base.
   *
   * <p>Internally, if QuickJack is active with a non-null spec, it emits screw-pile and steel
   * bracket items and returns; otherwise it skips solid bases or zero-bearer configurations, and
   * emits full-length bearer runs split into standard stock lengths via {@code splitRunToStock}.
   *
   * @param items mutable cut-list collector to append entries to
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results containing QuickJack and bearer plans
   * @param lengthMm shed length in millimetres used to split bearer runs into stock lengths
   */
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

  /**
   * Appends Stage 2 floor framing and decking cut-list entries.
   *
   * <p>Called by {@link #buildCutList} to detail perimeter rim joists, internal floor joists,
   * staggered floor noggins, and floor decking sheets.
   *
   * <p>Internally, it computes internal joist cut length as {@code max(100, widthMm - 2 *
   * joistThickness)}, splits the two rim joists across {@code lengthMm} into stock pieces, takes
   * noggin counts and lengths from {@code calc.floorTimberPlan()}, and formats decking dimensions
   * and waste metrics from {@code calc.floorDeckPlan()}.
   *
   * @param items mutable cut-list collector to append entries to
   * @param calc precomputed shed calculation results containing floor framing and deck plans
   * @param widthMm overall shed width in millimetres
   * @param lengthMm overall shed length in millimetres
   */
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

  /**
   * Appends Stage 3 wall framing, opening framing, noggin, and wall sheathing cut-list entries.
   *
   * <p>Called by {@link #buildCutList} to generate plates, studs, opening headers/trimmers,
   * horizontal noggins, and wall sheathing for level-eaves or mono-pitch wall geometries.
   *
   * <p>Internally, it computes stud counts per length and width wall using {@code ceil(span /
   * spacing) + 1} and inner end-wall plate length {@code max(100, widthMm - 2 * studDepth)},
   * branches on {@code ws.monoPitch()} and {@code ws.slopeAlongLength()} for plates/studs, then
   * delegates opening items to {@link OpeningsCutListSupport} before adding noggins and sheathing.
   *
   * @param items mutable cut-list collector to append entries to
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results containing wall height and timber plans
   * @param widthMm overall shed width in millimetres
   * @param lengthMm overall shed length in millimetres
   */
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

    OpeningsCutListSupport.addItems(items, params, calc, studLabel, studThickness, ws);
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

  /**
   * Appends wall plate and stud cut-list items for a mono-pitch roof sloping along the shed length.
   *
   * <p>Used by {@link #addWallCutListItems} when a flat roof falls from one gable/end wall to the
   * opposite end wall rather than front-to-back.
   *
   * <p>Internally, it calculates the raked top-plate length as {@code round(lengthMm /
   * cos(roofPitchRadians))} and adds level end-wall plates, level sole plates and raked double top
   * plates for the two long walls, high and low end-wall studs, and tapered long-wall studs.
   *
   * @param items mutable cut-list collector to append entries to
   * @param calc precomputed shed calculation results providing roof pitch and wall height spec
   * @param studLabel display section label for wall framing timber
   * @param lengthWallStuds stud count for a single length wall
   * @param widthWallStuds stud count for a single width/end wall
   * @param endInnerWidth net plate length in millimetres for the width/end walls
   * @param lengthMm overall shed length in millimetres
   */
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

  /**
   * Appends wall plate and stud cut-list items for a mono-pitch roof sloping across the shed width.
   *
   * <p>Used by {@link #addWallCutListItems} for pent, lean-to, and width-sloping flat roofs where
   * the front/long walls differ in height and the two end walls taper between them.
   *
   * <p>Internally, it calculates the raked end-wall top-plate length as {@code round(endInnerWidth
   * / cos(roofPitchRadians))} and adds level sole plates and raked top plates for the end walls,
   * high-side studs, low-eaves studs, and tapered end-wall stud ranges.
   *
   * @param items mutable cut-list collector to append entries to
   * @param calc precomputed shed calculation results providing roof pitch and wall height spec
   * @param studLabel display section label for wall framing timber
   * @param lengthWallStuds stud count for a single length wall
   * @param widthWallStuds stud count for a single width/end wall
   * @param endInnerWidth net plate length in millimetres for the width/end walls
   */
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

  /**
   * Appends Stage 4 roof framing, eaves noggin, roof decking, and roof finish cut-list entries.
   *
   * <p>Called by {@link #buildCutList} to cover rafters or flat-roof joists, ridge boards and ties
   * where applicable, plate-blocking noggins, OSB/ply roof decking, and weatherproofing finish.
   *
   * <p>Internally, it formats birdsmouth notch guidance from {@code calc.birdsmouthSpec()},
   * dispatches by roof type (gambrel/barn, flat, pent/lean-to, or apex), adds eaves noggins and
   * roof decking sheet counts/waste metrics, and delegates roof finish items to {@link
   * RoofFinishPlanSupport}.
   *
   * @param items mutable cut-list collector to append entries to
   * @param params shed configuration parameters
   * @param calc precomputed shed calculation results containing rafter, timber, and sheathing plans
   * @param widthMm overall shed width in millimetres
   */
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
    RoofFinishPlanSupport.addCutListItems(items, params, calc);
  }

  /**
   * Appends cut-list items specific to a gambrel (barn) truss roof.
   *
   * <p>Used by {@link #addRoofCutListItems} when the selected roof type is a barn or gambrel
   * profile with lower steep rafters and upper shallow rafters.
   *
   * <p>Internally, it derives truss pair count as {@code rafterMemberCount / 2} and adds lower
   * rafters, upper rafters using {@code secondaryRafterLengthM()}, full-length ridge board runs,
   * collar ties sized to {@code 75%} of shed width, and {@code 6} OSB/ply gusset plates per truss.
   *
   * @param items mutable cut-list collector to append entries to
   * @param calc precomputed shed calculation results
   * @param rafterLabel display section label for roof framing timber
   * @param rafterCutMm primary lower rafter cut length in millimetres
   * @param roofLenMm overall roof length in millimetres including overhangs
   * @param widthMm overall shed width in millimetres
   * @param birdsmouthNote formatted birdsmouth notch dimensions and angles for the lower rafters
   */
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
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Truss Gusset Plates",
            "12–18mm OSB/Ply Gussets",
            pairs * 6,
            "350x200mm (12–18mm OSB/Ply)",
            "Roof sheathing offcuts (18mm OSB3)",
            "6 per truss (both faces of 2 knuckles + 1 peak); glue & fix min. 6 fasteners/leg."));
  }

  /**
   * Appends cut-list items specific to a standard pitched apex roof.
   *
   * <p>Used by {@link #addRoofCutListItems} as the default pitched-roof framing breakdown when the
   * roof is not gambrel, flat, pent, or lean-to.
   *
   * <p>Internally, it computes truss pair count as {@code rafterMemberCount / 2} and emits apex
   * rafters with birdsmouth notes, a full-length ridge board split into stock pieces, ceiling/eaves
   * ties spanning {@code widthMm}, and {@code 2} peak truss gusset plates per pair.
   *
   * @param items mutable cut-list collector to append entries to
   * @param calc precomputed shed calculation results
   * @param rafterLabel display section label for roof framing timber
   * @param rafterCutMm rafter cut length in millimetres
   * @param roofLenMm overall roof length in millimetres including overhangs
   * @param widthMm overall shed width in millimetres
   * @param birdsmouthNote formatted birdsmouth notch dimensions and angles for the rafters
   */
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
    items.add(
        new CutListItemDto(
            STAGE_ROOF,
            "Truss Gusset Plates",
            "12–18mm OSB/Ply Gussets",
            pairs * 2,
            "350x180mm (12–18mm OSB/Ply)",
            "Roof sheathing offcuts (18mm OSB3)",
            "2 per truss (both faces of peak); glue & screw/nail."));
  }

  /**
   * Formats a human-readable source summary describing how noggins are supplied from stock vs
   * offcuts.
   *
   * <p>Used across floor, wall, and roof noggin cut-list entries so builders see whether noggins
   * come purely from framing offcuts, new timber lengths, or a mix of both.
   *
   * <p>Internally, it inspects {@code nogginsFromNewStock()} and {@code nogginsFromOffcuts()} on
   * {@code plan} and returns a single-source or comma-separated dual-source label.
   *
   * @param plan timber framing optimization plan containing offcut and new-stock noggin counts
   * @return formatted noggin sourcing description
   */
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
