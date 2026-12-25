package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import com.shedplanner.planner.service.ShedCalculationResult.WallHeightSpec;
import java.util.Locale;

/**
 * Formats detailed, readable DIY build instructions for each stage using structured sections
 * ({@code Overview:}, {@code Step-by-Step Guide:}, and {@code Design & Material Notes:}).
 */
final class StageInstructionBuilder {

  private static final String OVERVIEW_HEADING = "Overview:%n";
  private static final String STEPS_HEADING = "%n%nStep-by-Step Guide:%n";
  private static final String NOTES_HEADING = "%n%nDesign & Material Notes:%n";
  private static final String STEP_THREE_LINE = "3. %s%n";

  private StageInstructionBuilder() {}

  static String buildFoundationInstructions(ShedParameters params, ShedCalculationResult calc) {
    if (params.usesQuickJack() && calc.quickJackSpec() != null) {
      return buildQuickJackFoundationInstructions(params, calc);
    }
    if (params.isSolidBase()) {
      return String.format(
          Locale.ROOT,
          OVERVIEW_HEADING
              + "Prepare a solid, load-bearing %s base covering %.2f m2 (%.1fm x %.1fm footprint) "
              + "to distribute shed weight evenly and prevent ground moisture reaching the timber."
              + STEPS_HEADING
              + "1. Mark out the footprint plus a 100mm working margin using pegs and taut string lines. "
              + "Measure both diagonals and adjust until they match for a true square.%n"
              + "2. Excavate soft topsoil down to firm sub-soil and compact MOT Type 1 sub-base "
              + "in thin layers using a whacker plate for solid, drainage-friendly support.%n"
              + STEP_THREE_LINE
              + "4. Check finished level across both axes and lay 150mm damp proof course (DPC) strips "
              + "beneath all floor framing contact points."
              + NOTES_HEADING
              + "- Solid base type: %s (no ground screws or pier pillars required).%n"
              + "- Elevated alternative Option A (%s): %d supports with %s joists (%.2fm clear span).%n"
              + "- Elevated alternative Option B (%s): %d supports with %s joists (%.2fm clear span).",
          params.baseMaterial(),
          calc.floorAreaM2(),
          params.widthMeters(),
          params.lengthMeters(),
          solidBaseStep(params.baseMaterial()),
          params.baseMaterial(),
          calc.deeperTimberOption().label(),
          calc.deeperTimberOption().totalSupports(),
          calc.deeperTimberOption().section().displayLabel(),
          calc.deeperTimberOption().clearSpanM(),
          calc.moreSupportsOption().label(),
          calc.moreSupportsOption().totalSupports(),
          calc.moreSupportsOption().section().displayLabel(),
          calc.moreSupportsOption().clearSpanM());
    }

    String supportType = params.usesGroundScrews() ? "ground screws" : "concrete pier pillars";
    var alt =
        params.prefersMoreGroundSupports() ? calc.deeperTimberOption() : calc.moreSupportsOption();
    TimberFramePlan bearers = calc.bearerTimberPlan();
    String installStep =
        params.usesGroundScrews()
            ? "Drive the galvanised ground screws vertically to uniform depth, checking plumb as you turn "
                + "and leaving level mounting brackets aligned to the datum string line."
            : "Set concrete pier pillars on compacted pads or shallow footings, verifying tops sit flush "
                + "with the datum string line using a long spirit level or laser level.";
    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Install a non-solid elevated base (%s) for the %.1fm x %.1fm shed. "
            + "This raises the floor clear of damp ground and promotes under-floor airflow."
            + STEPS_HEADING
            + "1. Clear vegetation and lay permeable weed membrane pinned beneath the shed footprint "
            + "to suppress regrowth while allowing rain to drain.%n"
            + "2. Set out %d parallel bearer rows running the %.1fm length with %d %s per row "
            + "(%d total, spaced at most 1.50m along each bearer).%n"
            + STEP_THREE_LINE
            + "4. Cut and fit 100x100mm treated bearer beams (%dm total ordered; cut length %.2fm) across "
            + "the supports, fix with heavy-duty brackets/coach screws, and verify both diagonals match."
            + NOTES_HEADING
            + "- Bearer timber stock: %s — %.2fm waste (%.1f%%); reuse offcuts as packing/blocking pads.%n"
            + "- Active strategy: %s uses %s joists (%.2fm clear span) and %d total supports.%n"
            + "- Alternative: %s uses %d supports with %s joists (%.2fm clear span).",
        params.baseMaterial(),
        params.widthMeters(),
        params.lengthMeters(),
        calc.activeBearerRows(),
        params.lengthMeters(),
        calc.supportsPerBearer(),
        supportType,
        calc.activeGroundSupports(),
        installStep,
        calc.bearerLinearMeters(),
        bearers.totalCutLengthM(),
        bearers.formatStockSummary(),
        bearers.wasteMeters(),
        bearers.wastePercent(),
        calc.selectedFloorOption().label(),
        calc.selectedFloorOption().section().displayLabel(),
        calc.selectedFloorOption().clearSpanM(),
        calc.activeGroundSupports(),
        alt.label(),
        alt.totalSupports(),
        alt.section().displayLabel(),
        alt.clearSpanM());
  }

  static String buildFloorInstructions(ShedParameters params, ShedCalculationResult calc) {
    TimberFramePlan floorTimber = calc.floorTimberPlan();
    SheetMaterialPlan deckPlan = calc.floorDeckPlan();
    String deckSummary =
        params.usesFlooringBoards22mm()
            ? calc.flooring22Boards() + " x 22mm P5 T&G flooring boards"
            : calc.osb18FloorSheets() + " x 18mm OSB3 sheets";
    String deckFixNote =
        params.usesFlooringBoards22mm()
            ? "Apply exterior D4 wood glue along every tongue-and-groove joint and drive boards snugly together."
            : "Stagger sheet joints across joists and leave a 3mm expansion gap along panel edges.";
    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Build a rigid %.2f m2 floor deck framed at %dmm centres using %s C24 joists "
            + "and finished with %s."
            + STEPS_HEADING
            + "1. Cut outer rim joists and %d internal floor joists (%dm total ordered from %s). "
            + "Brush end-grain preservative onto every freshly cut end.%n"
            + "2. Assemble the outer perimeter frame on the base or bearers and check both diagonal "
            + "measurements match so the floor is completely square.%n"
            + "3. Mark joist positions at %dmm centres along the rim joists and hang each internal joist "
            + "flush using %d galvanised joist hangers and twist nails or structural screws.%n"
            + "4. Fit %d solid mid-span noggins (%dmm each; %d from offcuts, %d from new stock) between "
            + "joists to prevent twist and bounce.%n"
            + "5. Lay the decking perpendicular to the joists. %s Fix with exterior screws every 150mm "
            + "around board edges and 300mm across intermediate joists."
            + NOTES_HEADING
            + "- Floor timber stock: %s | cut length: %.2fm | offcuts reused for noggins: %.2fm | waste: %.2fm (%.1f%%).%n"
            + "- Selected floor option: %s (Deeper: %s / %d supports vs More Supports: %s / %d supports).%n"
            + "- Decking (%dx%dmm): %d sheets/boards (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 / %.1f%%). %s%n"
            + "- Alt decking quantities (incl. 10%% waste): %d x 18mm OSB3 OR %d x 22mm flooring boards. BOM includes %s.",
        calc.floorAreaM2(),
        params.studSpacingMm(),
        calc.selectedFloorOption().section().imperialLabel(),
        deckSummary,
        calc.floorJoistCount(),
        calc.floorJoistLinearMeters(),
        calc.selectedFloorOption().section().displayLabel(),
        params.studSpacingMm(),
        calc.joistHangerCount(),
        floorTimber.totalNogginsRequired(),
        floorTimber.nogginLengthMm(),
        floorTimber.nogginsFromOffcuts(),
        floorTimber.nogginsFromNewStock(),
        deckFixNote,
        floorTimber.formatStockSummary(),
        floorTimber.totalCutLengthM(),
        floorTimber.reusableOffcutM(),
        floorTimber.wasteMeters(),
        floorTimber.wastePercent(),
        calc.selectedFloorOption().label(),
        calc.deeperTimberOption().section().displayLabel(),
        calc.deeperTimberOption().totalSupports(),
        calc.moreSupportsOption().section().displayLabel(),
        calc.moreSupportsOption().totalSupports(),
        deckPlan.sheetLengthMm(),
        deckPlan.sheetWidthMm(),
        deckPlan.sheetsRequired(),
        deckPlan.purchasedAreaM2(),
        deckPlan.netCoveredAreaM2(),
        deckPlan.wasteAreaM2(),
        deckPlan.wastePercent(),
        deckPlan.offcutReuseNote(),
        calc.osb18FloorSheets(),
        calc.flooring22Boards(),
        deckSummary);
  }

  static String buildWallInstructions(ShedParameters params, ShedCalculationResult calc) {
    WallHeightSpec ws = calc.wallHeightSpec();
    TimberFramePlan wallTimber = calc.wallTimberPlan();
    SheetMaterialPlan wallSheath = calc.wallSheathingPlan();
    String overviewText;
    String frameStep;
    String wallHeightNote;
    String doorNote =
        params.isFrontOnLengthWall()
            ? String.format(
                Locale.ROOT,
                "Front elevation is the %.1fm length wall; frame the doorway (850x1900mm) on the"
                    + " %s wall.",
                params.lengthMeters(),
                params.doorPlacement())
            : "Frame the doorway (850x1900mm) on the " + params.doorPlacement() + " wall.";
    String windowLocation = WallFrameSpec.describeWindowPlacement(params);
    String windowStepNote =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                " Frame %d x 600x600mm window opening(s) on %s with header, sill, and cripple"
                    + " studs. See the 4 individual wall diagrams below.",
                calc.windowCount(),
                windowLocation)
            : " See the 4 individual wall diagrams below.";
    String windowSummaryNote =
        calc.windowCount() > 0
            ? String.format(
                Locale.ROOT,
                "- Windows: %d x 600x600mm glazed shed window unit(s) (%s) deducted from wall"
                    + " sheathing/cladding area.%n",
                calc.windowCount(),
                windowLocation)
            : "- Windows: Windowless design (no window openings framed).%n";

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
              "Build the tall wall with %dmm studs (%.2fm) and opposite low wall with %dmm studs"
                  + " (%.2fm). Build both %.1fm tapered walls with %.1f deg raked top plates,"
                  + " stepping studs down ~%dmm per bay. %s%s",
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
              "- Flat-roof fall (%s): High wall %.2fm (%dmm studs), Low wall %.2fm (%dmm studs),"
                  + " difference %dmm.%n%s",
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
              "Construct four framed walls for the %.1fm x %.1fm %s shed using %s at %dmm centres. "
                  + "One long (%.1fm) wall MUST be built taller (%.2fm / %dmm) than the opposite low eaves wall "
                  + "(%.2fm / %dmm) to create the %.1f deg roof slope.",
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
              "Build the tall wall flat with %dmm studs (%.2fm total height) and the opposite low eaves wall "
                  + "with %dmm studs (%.2fm total height). Build both %.1fm end walls with %.1f deg raked top plates, "
                  + "stepping studs down ~%dmm per bay from high to low. %s%s",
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
              "- Pent/Lean-To heights: High wall %.2fm (%dmm studs), Low wall %.2fm (%dmm studs), difference %dmm.%n%s",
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
              "Construct and sheath four uniform-height framed walls (%.1fm x %.1fm x %.1fm) using %s "
                  + "timber at %dmm centres, clad internally in 9mm OSB3 for racking strength.",
              params.widthMeters(),
              params.lengthMeters(),
              params.heightMeters(),
              calc.wallStudSection().displayLabel(),
              params.studSpacingMm());
      frameStep =
          String.format(
              Locale.ROOT,
              "Build all four walls flat on the floor deck using %dmm studs (%.2fm total eaves height). "
                  + "%s Use doubled king/jack studs and a horizontal lintel header.%s",
              ws.lowStudCutMm(),
              ws.lowWallHeightMm() / 1000.0,
              doorNote,
              windowStepNote);
      wallHeightNote = windowSummaryNote;
    }

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "%s"
            + STEPS_HEADING
            + "1. Cut sole plates, double top plates, %d vertical studs, and %d mid-height noggins "
            + "(%dmm each; %d from offcuts, %d from new stock) from %s (%dm ordered).%n"
            + "2. %s%n"
            + "3. Stand the first two corner walls upright with temporary diagonal braces, check plumb "
            + "on both faces, and screw sole plates into the floor joists.%n"
            + "4. Stand the remaining walls, tie corners together with the overlapping second top plate, "
            + "and check diagonal/slope alignment.%n"
            + "5. Fix %d x 9mm OSB3 sheathing sheets (2440x1220mm) flush with corners, leaving 3mm "
            + "expansion gaps and fixing every 150mm on edges and 300mm on intermediate studs."
            + NOTES_HEADING
            + "%s"
            + "- Wall timber stock: %s | cut length: %.2fm | offcuts reused for noggins: %.2fm | waste: %.2fm (%.1f%%).%n"
            + "- Wall sheathing: %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 / %.1f%%). %s",
        overviewText,
        calc.wallStudCount(),
        wallTimber.totalNogginsRequired(),
        wallTimber.nogginLengthMm(),
        wallTimber.nogginsFromOffcuts(),
        wallTimber.nogginsFromNewStock(),
        calc.wallStudSection().displayLabel(),
        calc.wallTimberLinearMeters(),
        frameStep,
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
        wallSheath.wastePercent(),
        wallSheath.offcutReuseNote());
  }

  static String buildRoofInstructions(ShedParameters params, ShedCalculationResult calc) {
    TimberFramePlan roofTimber = calc.roofTimberPlan();
    SheetMaterialPlan roofSheath = calc.roofSheathingPlan();
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    String birdsmouthLocation =
        bm.cutsPerRafter() == 2
            ? "both ends of each rafter (over high and low wall plates)"
            : "the eaves tail end of each rafter";
    String birdsmouthStep =
        String.format(
            Locale.ROOT,
            "Mark %d birdsmouth notch(es) at %s, starting %dmm in from the rafter end (300mm / 1 ft horizontal overhang). "
                + "Cut a %.1f deg seat cut (%dmm long) and %.1f deg plumb heel cut (%dmm vertical); notch depth goes %dmm "
                + "perpendicularly into the timber (max 1/3 depth = %dmm).",
            bm.cutsPerRafter(),
            birdsmouthLocation,
            bm.distanceFromEndMm(),
            bm.seatCutAngleDeg(),
            bm.seatCutLengthMm(),
            bm.plumbCutAngleDeg(),
            bm.plumbCutDepthMm(),
            bm.perpendicularDepthMm(),
            bm.maxAllowedDepthMm());
    String purlinNote =
        calc.requiresIntermediatePurlin()
            ? System.lineSeparator()
                + "- WARNING: Clear span exceeds single C24 stock span table limit — install an intermediate purlin or central support beam."
            : "";

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Construct the %s (%.1f deg pitch, %.2fm rise, %.2fm clear span) with a 300mm (1 ft) overhang "
            + "on every side using %s timber sized to UK C24 span tables, decked in 18mm OSB3 and finished with %s."
            + STEPS_HEADING
            + "1. Cut %d rafters/roof joists (%dm total ordered incl. ridge/ties and 300mm overhangs on all sides) "
            + "and %d eaves blocking noggins (%dmm; %d from offcuts, %d from new stock) from %s.%n"
            + "2. %s%n"
            + STEP_THREE_LINE
            + "4. Fix fascia and bargeboards flush with rafter tails, then install %d x 18mm OSB3 roof boards "
            + "perpendicular to rafters with staggered joints and 3mm expansion gaps.%n"
            + "5. %s"
            + NOTES_HEADING
            + "- Roof timber stock: %s | cut length: %.2fm | offcuts reused: %.2fm | waste: %.2fm (%.1f%%).%n"
            + "- Birdsmouth spec: %dmm from end | %.1f deg seat / %.1f deg plumb | %dmm deep (%dmm vert x %dmm seat).%n"
            + "- Roof sheathing (300mm overhang all sides): %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 / %.1f%%).%s",
        params.roofType(),
        calc.roofPitchDegrees(),
        calc.roofRiseM(),
        calc.roofClearSpanM(),
        calc.rafterSection().displayLabel(),
        params.roofingMaterial(),
        calc.rafterMemberCount(),
        calc.roofTimberLinearMeters(),
        roofTimber.totalNogginsRequired(),
        roofTimber.nogginLengthMm(),
        roofTimber.nogginsFromOffcuts(),
        roofTimber.nogginsFromNewStock(),
        calc.rafterSection().displayLabel(),
        birdsmouthStep,
        roofFramingStep(params, calc),
        calc.osb18RoofSheets(),
        weatherproofingStep(params.roofingMaterial()),
        roofTimber.formatStockSummary(),
        roofTimber.totalCutLengthM(),
        roofTimber.reusableOffcutM(),
        roofTimber.wasteMeters(),
        roofTimber.wastePercent(),
        bm.distanceFromEndMm(),
        bm.seatCutAngleDeg(),
        bm.plumbCutAngleDeg(),
        bm.perpendicularDepthMm(),
        bm.plumbCutDepthMm(),
        bm.seatCutLengthMm(),
        roofSheath.sheetsRequired(),
        roofSheath.purchasedAreaM2(),
        roofSheath.netCoveredAreaM2(),
        roofSheath.wasteAreaM2(),
        roofSheath.wastePercent(),
        purlinNote);
  }

  static String buildCladdingInstructions(ShedParameters params, ShedCalculationResult calc) {
    String lowerCladding = params.cladding().toLowerCase(Locale.ROOT);
    String wasteLabel = lowerCladding.contains("feather") ? "15%" : "10%";
    String windowMembraneNote =
        params.includeWindows()
            ? " and window reveals, fitting drip flashings above window heads"
            : "";
    String windowSealNote =
        params.includeWindows()
            ? ", window trim, and exterior silicone sealant around window frames"
            : "";
    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Protect the 9mm OSB3 sheathing with a breathable weather barrier and finish the exterior "
            + "in %s cladding across %.2f m2 of net wall and gable area."
            + STEPS_HEADING
            + "1. Staple %d roll(s) of breathable wall membrane horizontally starting at the bottom edge. "
            + "Overlap upper courses over lower by at least 150mm so rain sheds outward, and wrap cleanly "
            + "into the door reveal%s.%n"
            + "2. Fix vertical treated battens (approx. 25x38mm) aligned over each wall stud to form a "
            + "ventilated drainage cavity, and staple insect mesh along the bottom gap.%n"
            + STEP_THREE_LINE
            + "4. Fasten timber cladding with %d pack(s) of stainless annular ring nails to prevent "
            + "corrosion staining, then fit corner trim strips, door architrave%s neatly."
            + NOTES_HEADING
            + "- Cladding allowance: %.2f m2 net wall/gable area plus %s cutting/overlap waste = %d m2 ordered.%n"
            + "- Maintain a minimum 150mm clearance between bottom cladding edge and surrounding soil.",
        params.cladding(),
        calc.netWallAreaM2(),
        calc.breatherMembraneRolls(),
        windowMembraneNote,
        claddingInstallStep(lowerCladding),
        calc.claddingNailPacks(),
        windowSealNote,
        calc.netWallAreaM2(),
        wasteLabel,
        calc.claddingAreaM2());
  }

  private static String buildQuickJackFoundationInstructions(
      ShedParameters params, ShedCalculationResult calc) {
    ShedCalculationResult.QuickJackSpec spec = calc.quickJackSpec();
    var alt =
        params.prefersMoreGroundSupports() ? calc.deeperTimberOption() : calc.moreSupportsOption();
    String capacityWarning =
        spec.exceedsPlateCapacity()
            ? System.lineSeparator()
                + "- WARNING: Load per jack exceeds the 12\" (300mm) plate rating (1000 kg) —"
                + " switch to More Ground Supports or add extra jacks."
            : "";
    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Install an adjustable QuickJack Pro (Soft Surfaces) base for the %.1fm x %.1fm shed"
            + " using %d jacks (%d x %d grid) with %s bearing plates, screw piles, and zinc-plated"
            + " steel brackets (%d Corner, %d T-Bracket, %d Cross Plate)."
            + STEPS_HEADING
            + "1. Clear vegetation and lay permeable weed membrane beneath the shed footprint to"
            + " suppress regrowth while preserving drainage.%n"
            + "2. Bolt %d Corner, %d T-Bracket, and %d Cross Plate brackets directly to your 47mm"
            + " (2in) C24 floor framing grid — no separate 100x100mm bearer beams required.%n"
            + "3. Drive the %d QuickJack screw piles vertically through the brackets into the soft"
            + " ground and attach the %s bearing plates.%n"
            + "4. Level the entire frame across both diagonals using a spanner (up to 200mm / 8in"
            + " vertical adjustment available on uneven ground)."
            + NOTES_HEADING
            + "- Estimated total load: %.0f kg (~%.0f kg per jack vs %d kg max rating for %s).%n"
            + "- Active strategy: %s uses %s joists (%.2fm clear span) and %d total jacks.%n"
            + "- Alternative: %s uses %d supports with %s joists (%.2fm clear span).%s",
        params.widthMeters(),
        params.lengthMeters(),
        spec.totalJacks(),
        spec.rows(),
        spec.cols(),
        spec.basePlateLabel(),
        spec.cornerBrackets(),
        spec.tBrackets(),
        spec.crossBrackets(),
        spec.cornerBrackets(),
        spec.tBrackets(),
        spec.crossBrackets(),
        spec.totalJacks(),
        spec.basePlateLabel(),
        spec.estimatedTotalLoadKg(),
        spec.loadPerJackKg(),
        spec.maxLoadPerJackKg(),
        spec.basePlateLabel(),
        calc.selectedFloorOption().label(),
        calc.selectedFloorOption().section().displayLabel(),
        calc.selectedFloorOption().clearSpanM(),
        spec.totalJacks(),
        alt.label(),
        alt.totalSupports(),
        alt.section().displayLabel(),
        alt.clearSpanM(),
        capacityWarning);
  }

  private static String solidBaseStep(String baseMaterial) {
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("concrete")) {
      return "Build level timber shuttering, pour 100mm of C25 ready-mix concrete, tamp and float smooth, "
          + "and allow proper curing before loading timber frames.";
    }
    if (lower.contains("grid")) {
      return "Lay a screeded bedding layer, click the 500x500mm interlocking plastic grids together "
          + "across the footprint, and infill cells flush with 20mm drainage pea gravel.";
    }
    if (lower.contains("gravel")) {
      return "Install treated timber or metal edging rails around the perimeter, lay 80mm of 20mm pea gravel, "
          + "and rake and compact flat for free-draining support.";
    }
    return "Screed a 40-50mm sharp sand bedding layer flat, then lay 600x600mm concrete paving slabs "
        + "tightly together, tapping level with a rubber mallet.";
  }

  private static String roofFramingStep(ShedParameters params, ShedCalculationResult calc) {
    int spacingMm = params.studSpacingMm();
    if (params.isFlatRoof()) {
      String fallAxis = params.isFlatRoofAlongLength() ? "length" : "width";
      return String.format(
          Locale.ROOT,
          "Fix flat roof joists at %dmm centres with the calculated %.1f deg drainage fall along"
              + " the %s and 300mm (1 ft) overhangs on every side; EPDM or liquid membrane is"
              + " recommended for shallow flat-roof falls.",
          spacingMm,
          calc.roofPitchDegrees(),
          fallAxis);
    }
    String lower = params.roofType().toLowerCase(Locale.ROOT);
    if (lower.contains("pent") || lower.contains("lean")) {
      return "Fix roof joists at "
          + spacingMm
          + "mm centres with 300mm (1 ft) overhangs on every side, and fit solid blocking over the high and low plates.";
    }
    if (lower.contains("barn") || lower.contains("gambrel")) {
      return "Assemble gusseted lower (60 deg) and upper (20 deg) rafter trusses on a flat jig, "
          + "lift onto top plates at "
          + spacingMm
          + "mm centres with 300mm (1 ft) overhangs, and brace along the ridge and knuckle joints.";
    }
    return "Prop the central ridge board at the calculated rise, fix opposing rafter pairs at "
        + spacingMm
        + "mm centres with 300mm (1 ft) overhangs, and add collar/eaves ties to prevent wall spread.";
  }

  private static String weatherproofingStep(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    if (lower.contains("epdm")) {
      return "Sweep the OSB3 deck clean, relax the EPDM rubber membrane for 30 minutes, bond with "
          + "water-based deck adhesive and contact edge adhesive, broom smooth, and fit drip trims.";
    }
    if (lower.contains("metal")) {
      return "Lay breathable underlay, align box-profile metal sheets square to the eaves with a 50mm "
          + "drip overhang, lap one full corrugation, and fix with EPDM-washer screws.";
    }
    if (lower.contains("shingle")) {
      return "Fit an eaves starter strip, nail bitumen felt shingles upward with staggered tabs, "
          + "and finish the ridge cleanly with folded ridge capping shingles.";
    }
    if (lower.contains("liquid")) {
      return "Prime OSB3 board joints with reinforcing mesh tape, roll on an even first coat of "
          + "liquid roof membrane, allow to cure, and apply a second full waterproof coat.";
    }
    return "Roll heavy-duty bitumen felt horizontally from the eaves upward with minimum 150mm overlaps, "
        + "fix with galvanised clout nails and lap adhesive, and cap the ridge and verges neatly.";
  }

  private static String claddingInstallStep(String lowerCladding) {
    if (lowerCladding.contains("feather")) {
      return "Fit feather edge boards horizontally with the thick edge down, overlapping each course "
          + "by approx. 25mm, and nail just above the overlap so boards can move without splitting.";
    }
    if (lowerCladding.contains("log")) {
      return "Interlock loglap boards horizontally with tongues facing upward, checking level every "
          + "few courses and staggering end joints over battens.";
    }
    if (lowerCladding.contains("metal")) {
      return "Install vertical box-profile metal cladding sheets with one-corrugation side laps "
          + "using EPDM-washer screws into horizontal rails, and fit drip flashings above openings.";
    }
    return "Fix tongue-and-groove shiplap boards horizontally with tongues facing upward so rainwater "
        + "sheds away from the joint, verifying level every 4-5 courses.";
  }
}
