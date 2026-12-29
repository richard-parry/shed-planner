package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.util.Locale;

/**
 * Formats detailed, readable DIY build instructions for each stage using structured sections
 * ({@code Overview:}, {@code Step-by-Step Guide:}, and {@code Design & Material Notes:}).
 */
@SuppressWarnings("PMD.TooManyMethods")
final class StageInstructionBuilder {

  private static final String OVERVIEW_HEADING = "Overview:%n";
  private static final String STEPS_HEADING = "%n%nStep-by-Step Guide:%n";
  private static final String NOTES_HEADING = "%n%nDesign & Material Notes:%n";
  private static final String STEP_THREE_LINE = "3. %s%n";

  private StageInstructionBuilder() {}

  /**
   * Generates the Stage 1 foundation build instructions tailored to the selected base type.
   *
   * <p>Used by build-plan assemblers to provide DIY overview, numbered steps, and engineering notes
   * for concrete/slab/grid/gravel solid bases, elevated ground-screw/pier foundations, or QuickJack
   * Pro grids.
   *
   * <p>Delegates to {@link #buildQuickJackFoundationInstructions(ShedParameters,
   * ShedCalculationResult)} when QuickJack is active; formats solid-base excavation, sub-base, and
   * {@link #solidBaseStep(String)} instructions with elevated option comparisons when {@link
   * ShedParameters#isSolidBase()} is true; otherwise formats elevated bearer-row, support-spacing,
   * and timber stock summaries.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result containing support counts and bearer timber plans
   * @return formatted multi-section foundation instruction string
   */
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

  /**
   * Generates the Stage 2 floor framing and decking instructions.
   *
   * <p>Used to guide users through cutting rim/internal joists, hanging joists at configured
   * centers, installing mid-span noggins, and fixing either 18mm OSB3 or 22mm T&amp;G flooring
   * boards.
   *
   * <p>Pulls joist counts, noggin allocation (from offcuts vs. new stock), timber waste metrics,
   * and sheet/board layout stats from {@code calc.floorTimberPlan()} and {@code
   * calc.floorDeckPlan()}, formatting them into overview, step-by-step, and material-note sections.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result containing floor timber and deck plans
   * @return formatted multi-section floor construction instructions
   */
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

  /**
   * Generates the Stage 3 wall framing and sheathing instructions.
   *
   * <p>Used by stage plan generators to obtain detailed wall stud, header, opening, and OSB3
   * sheathing guidance.
   *
   * <p>Delegates directly to {@link WallInstructionBuilder#build(ShedParameters,
   * ShedCalculationResult)}.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result
   * @return formatted multi-section wall construction instructions
   */
  static String buildWallInstructions(ShedParameters params, ShedCalculationResult calc) {
    return WallInstructionBuilder.build(params, calc);
  }

  /**
   * Generates the Stage 4 roof framing, decking, and weatherproofing instructions.
   *
   * <p>Used by stage plan generators to produce roof-type-specific rafter, birdsmouth, covering,
   * trim, and guttering instructions.
   *
   * <p>Delegates directly to {@link RoofInstructionBuilder#build(ShedParameters,
   * ShedCalculationResult)}.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result
   * @return formatted multi-section roof construction instructions
   */
  static String buildRoofInstructions(ShedParameters params, ShedCalculationResult calc) {
    return RoofInstructionBuilder.build(params, calc);
  }

  /**
   * Generates the exterior cladding, breather membrane, battening, and finish coating instructions.
   *
   * <p>Used for the final weatherproofing and exterior finish build stage.
   *
   * <p>Determines waste percentage (15% for feather edge, 10% otherwise), delegates orientation
   * tags, batten/counter-batten steps, cladding installation steps, window sealing notes, and
   * exterior coating notes to private helpers, and formats the combined guide.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result containing cladding area, membrane rolls, nail
   *     packs, and finish tin counts
   * @return formatted multi-section cladding and exterior finish instructions
   */
  static String buildCladdingInstructions(ShedParameters params, ShedCalculationResult calc) {
    String lowerCladding = params.cladding().toLowerCase(Locale.ROOT);
    boolean vertical = params.isVerticalCladding();
    String wasteLabel = lowerCladding.contains("feather") ? "15%" : "10%";
    String windowMembraneNote =
        params.includeWindows()
            ? " and window reveals, fitting drip flashings above window heads"
            : "";
    String windowSealNote = buildWindowSealNote(params);
    String battenStep = buildCladdingBattenStep(vertical);
    String orientationTag = buildCladdingOrientationTag(params, vertical);
    String orientationNote = buildCladdingOrientationNote(params, vertical);
    String finishNote = buildExteriorFinishNote(params, calc);
    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Protect the 9mm OSB3 sheathing with a breathable weather barrier and finish the"
            + " exterior in %s cladding%s across %.2f m2 of net wall and gable area."
            + STEPS_HEADING
            + "1. Staple %d roll(s) of breathable wall membrane horizontally starting at the bottom"
            + " edge. Overlap upper courses over lower by at least 150mm so rain sheds outward, and"
            + " wrap cleanly into the door reveal%s.%n"
            + "%s%n"
            + STEP_THREE_LINE
            + "4. Fasten timber cladding with %d pack(s) of stainless annular ring nails to prevent"
            + " corrosion staining, then fit corner trim strips, door architrave%s neatly."
            + NOTES_HEADING
            + "- Cladding allowance: %.2f m2 net wall/gable area plus %s cutting/overlap waste ="
            + " %d m2 ordered.%n"
            + "- Maintain a minimum 150mm clearance between bottom cladding edge and surrounding"
            + " soil.%s%s",
        params.cladding(),
        orientationTag,
        calc.netWallAreaM2(),
        calc.breatherMembraneRolls(),
        windowMembraneNote,
        battenStep,
        claddingInstallStep(lowerCladding, vertical),
        calc.claddingNailPacks(),
        windowSealNote,
        calc.netWallAreaM2(),
        wasteLabel,
        calc.claddingAreaM2(),
        orientationNote,
        finishNote);
  }

  /**
   * Builds the trim and sealant clause appended to Step 4 of cladding instructions when windows are
   * present.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Returns an empty string if windows are disabled; otherwise distinguishes uPVC trims and
   * low-modulus neutral-cure silicone from standard timber window trim and exterior silicone.
   *
   * @param params normalized shed parameters
   * @return window trim and sealant clause, or an empty string
   */
  private static String buildWindowSealNote(ShedParameters params) {
    if (!params.includeWindows()) {
      return "";
    }
    return params.openingsConfig().windowType().isUpvc()
        ? ", uPVC trims, and low-modulus neutral-cure silicone around uPVC window frames"
        : ", window trim, and exterior silicone sealant around window frames";
  }

  /**
   * Builds Step 2 of the cladding guide describing treated drainage battens or vertical
   * counter-battens.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Returns two-layer vertical-then-horizontal counter-batten instructions when {@code vertical}
   * is {@code true}, or single-layer vertical batten instructions aligned to wall studs otherwise.
   *
   * @param vertical whether cladding boards are installed vertically
   * @return numbered Step 2 batten installation text
   */
  private static String buildCladdingBattenStep(boolean vertical) {
    return vertical
        ? "2. Counter-batten for vertical cladding: fix vertical treated battens (25x38mm) over"
            + " each wall stud FIRST to form a ventilated drainage cavity (with insect mesh"
            + " along the bottom), THEN fix horizontal treated fixing battens (25x38mm) at"
            + " 400–600mm vertical centres to carry the vertical boards."
        : "2. Fix vertical treated battens (approx. 25x38mm) aligned over each wall stud to"
            + " form a ventilated drainage cavity, and staple insect mesh along the bottom gap.";
  }

  /**
   * Returns a parenthetical orientation tag for cladding overviews when orientation is
   * configurable.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Returns {@code ""} if {@link ShedParameters#supportsCladdingOrientation()} is {@code false};
   * otherwise returns {@code " (vertical)"} or {@code " (horizontal)"}.
   *
   * @param params normalized shed parameters
   * @param vertical whether cladding is installed vertically
   * @return orientation parenthetical tag, or an empty string
   */
  private static String buildCladdingOrientationTag(ShedParameters params, boolean vertical) {
    if (!params.supportsCladdingOrientation()) {
      return "";
    }
    return vertical ? " (vertical)" : " (horizontal)";
  }

  /**
   * Formats the cladding orientation bullet point in the notes section when orientation is
   * supported.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Returns {@code ""} when orientation is unsupported; otherwise formats horizontal or vertical
   * guidance including counter-batten and 15-30 degree drip-bevel reminders for vertical boards.
   *
   * @param params normalized shed parameters
   * @param vertical whether cladding is installed vertically
   * @return formatted orientation note line, or an empty string
   */
  private static String buildCladdingOrientationNote(ShedParameters params, boolean vertical) {
    if (!params.supportsCladdingOrientation()) {
      return "";
    }
    return String.format(
        Locale.ROOT,
        "%n- Cladding orientation: %s%s.",
        vertical ? "Vertical" : "Horizontal",
        vertical ? " (counter-battened; bevel bottom board ends 15–30 deg to shed drips)" : "");
  }

  /**
   * Formats the exterior coating bullet point when paint, stain, or preservative tins are required.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Checks {@link ShedFinishSpec#requiresCoatingTins()}; returns {@code ""} when
   * untreated/default or formats the 2-coat colour, finish type, and 2.5L tin count from {@code
   * calc.finishCoatingTins()}.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result providing finish tin count
   * @return formatted exterior coating note line, or an empty string
   */
  private static String buildExteriorFinishNote(ShedParameters params, ShedCalculationResult calc) {
    if (!params.finishSpec().requiresCoatingTins()) {
      return "";
    }
    return String.format(
        Locale.ROOT,
        "%n- Exterior coating: apply 2 coats of %s (%s) — %d x 2.5L tin(s) included.",
        params.finishSpec().finishColour(),
        params.finishSpec().finishType(),
        calc.finishCoatingTins());
  }

  /**
   * Generates Stage 1 foundation instructions specifically for a QuickJack Pro adjustable support
   * grid.
   *
   * <p>Called by {@link #buildFoundationInstructions(ShedParameters, ShedCalculationResult)} when
   * QuickJack is active and computed in {@code calc.quickJackSpec()}.
   *
   * <p>Formats grid counts, Corner/T-Bracket/Cross Plate quantities, screw-pile installation, 200mm
   * spanner leveling, load-per-jack vs. plate capacity metrics, alternative floor strategy
   * comparisons, and an overload warning if {@code spec.exceedsPlateCapacity()} is {@code true}.
   *
   * @param params normalized shed parameters
   * @param calc engineering calculation result containing the {@code QuickJackSpec}
   * @return formatted QuickJack foundation instructions
   */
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

  /**
   * Returns Step 3 laying/pouring instructions tailored to the selected solid base material.
   *
   * <p>Called by {@link #buildFoundationInstructions(ShedParameters, ShedCalculationResult)} for
   * solid foundations.
   *
   * <p>Matches lowercased {@code baseMaterial} for {@code "concrete"} (C25 slab), {@code "grid"}
   * (500x500mm gravel-filled grids), or {@code "gravel"} (80mm edged pea gravel), falling back to
   * screeded sand and 600x600mm paving slabs.
   *
   * @param baseMaterial configured solid base material name
   * @return Step 3 construction guidance for that solid base type
   */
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

  /**
   * Returns Step 3 cladding installation guidance matched to the cladding profile and orientation.
   *
   * <p>Called by {@link #buildCladdingInstructions(ShedParameters, ShedCalculationResult)}.
   *
   * <p>Matches lowercased cladding name for feather edge, loglap, box-profile metal sheets, or
   * shiplap (horizontal vs. vertical), defaulting to tongue-and-groove (vertical or horizontal)
   * installation instructions.
   *
   * @param lowerCladding lowercased cladding material name
   * @param vertical whether vertical installation is enabled
   * @return Step 3 cladding installation guidance
   */
  private static String claddingInstallStep(String lowerCladding, boolean vertical) {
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
    if (lowerCladding.contains("shiplap")) {
      if (vertical) {
        return "Fit shiplap boards vertically onto horizontal counter-battens, facing the rebate"
            + " away from the prevailing wind, checking plumb every 3–4 boards, bevel-cutting"
            + " bottom ends 15–30 deg for drip shedding, and sealing all cut ends.";
      }
      return "Fit shiplap weatherboards horizontally with the tongue facing upward and the scalloped"
          + " weather-drip rebate facing downward/outward so rainwater sheds cleanly, checking"
          + " level every 4–5 courses.";
    }
    if (vertical) {
      return "Fit tongue-and-groove boards vertically onto horizontal counter-battens, facing the"
          + " groove edge away from the prevailing wind, checking plumb every 3–4 boards,"
          + " bevel-cutting bottom ends 15–30 deg for drip shedding, and sealing all cut ends.";
    }
    return "Fix tongue-and-groove boards horizontally with tongues facing upward so rainwater sheds"
        + " away from the joint, verifying level every 4–5 courses.";
  }
}
