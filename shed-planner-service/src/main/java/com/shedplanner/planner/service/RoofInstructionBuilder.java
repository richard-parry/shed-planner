package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.BirdsmouthSpec;
import com.shedplanner.planner.service.ShedCalculationResult.SheetMaterialPlan;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.util.Locale;

/**
 * Generates detailed Stage 4 roof framing, truss jig, gusset plate, birdsmouth, and weatherproofing
 * instructions — with step-by-step truss assembly guidance for Apex and Barn (Gambrel) roofs.
 */
final class RoofInstructionBuilder {

  private static final String OVERVIEW_HEADING = "Overview:%n";
  private static final String STEPS_HEADING = "%n%nStep-by-Step Guide:%n";
  private static final String NOTES_HEADING = "%n%nDesign & Material Notes:%n";
  private static final double GAMBREL_LOWER_RUN_RATIO = 0.125;
  private static final double GAMBREL_COLLAR_RATIO = 0.75;

  private RoofInstructionBuilder() {}

  static String build(ShedParameters params, ShedCalculationResult calc) {
    String lower = params.roofType().toLowerCase(Locale.ROOT);
    if (lower.contains("barn") || lower.contains("gambrel")) {
      return buildGambrelInstructions(params, calc);
    }
    if (!params.isFlatRoof() && !lower.contains("pent") && !lower.contains("lean")) {
      return buildApexInstructions(params, calc);
    }
    return buildMonoPitchOrFlatInstructions(params, calc);
  }

  private static String buildApexInstructions(ShedParameters params, ShedCalculationResult calc) {
    TimberFramePlan roofTimber = calc.roofTimberPlan();
    SheetMaterialPlan roofSheath = calc.roofSheathingPlan();
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    int pairs = calc.rafterMemberCount() / 2;
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int riseMm = (int) Math.round(calc.roofRiseM() * 1000.0);
    int rafterMm = (int) Math.round(calc.rafterCutLengthM() * 1000.0);
    int totalGussets = pairs * 2;
    String timberLabel = calc.rafterSection().displayLabel();

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Construct %d Apex roof trusses (%.1f deg pitch, %.2fm / %dmm rise, %.2fm clear"
            + " span) with 300mm (1 ft) overhang on all sides using %s C24 timber, decked in 18mm"
            + " OSB3 and finished with %s."
            + STEPS_HEADING
            + "1. Build a full-size truss jig on the floor deck: snap a %.2fm (%dmm) baseline,"
            + " mark the exact centreline, and measure %dmm vertically to locate the peak. Use"
            + " scrap timber locator blocks to hold the first pattern pair.%n"
            + "2. Batch-cut %d rafters (%dmm each, %dm ordered) with a %.1f deg plumb peak cut."
            + " %s%n"
            + "3. Assemble gusseted Apex trusses in the jig: align each pair tight at the peak,"
            + " apply exterior D4 wood glue, and screw/nail %d x 12-18mm OSB/ply triangular gussets"
            + " (~350x180mm) to BOTH faces (2 per truss). Fix %dmm ceiling/eaves ties across the"
            + " full span to stop wall spread (or stick-build onto a central ridge board).%n"
            + "4. Stand and brace both gable end trusses first (add vertical gable infill studs at"
            + " %dmm centres). Run a taut peak string line, set intermediate trusses at %dmm"
            + " centres with truss/hurricane clips, fit %d eaves blocking noggins (%dmm), and add"
            + " diagonal wind bracing.%n"
            + "5. Fit fascias and bargeboards flush with rafter tails, lay %d x 18mm OSB3 sheets"
            + " staggered with 3mm expansion gaps, and finish weatherproofing. %s"
            + NOTES_HEADING
            + "- Apex cut angles: %.1f deg peak plumb | %.1f deg eaves seat | 2 gussets/truss"
            + " (both faces, %d total).%n"
            + "- Roof timber stock: %s | cut length: %.2fm | offcuts reused: %.2fm | waste: %.2fm"
            + " (%.1f%%).%n"
            + "- Birdsmouth spec: %dmm from end | %.1f deg seat / %.1f deg plumb | %dmm deep"
            + " (%dmm vert x %dmm seat, max %dmm).%n"
            + "- Roof sheathing: %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 /"
            + " %.1f%%).%s%s%s",
        pairs,
        calc.roofPitchDegrees(),
        calc.roofRiseM(),
        riseMm,
        calc.roofClearSpanM(),
        timberLabel,
        params.roofingMaterial(),
        params.widthMeters(),
        widthMm,
        riseMm,
        calc.rafterMemberCount(),
        rafterMm,
        calc.roofTimberLinearMeters(),
        calc.roofPitchDegrees(),
        birdsmouthSentence(bm, "the eaves tail end of each rafter"),
        totalGussets,
        widthMm,
        params.studSpacingMm(),
        params.studSpacingMm(),
        roofTimber.totalNogginsRequired(),
        roofTimber.nogginLengthMm(),
        calc.osb18RoofSheets(),
        weatherproofingStep(params.roofingMaterial())
            + RoofFinishPlanSupport.buildTrimAndGutteringStep(params, calc),
        calc.roofPitchDegrees(),
        bm.seatCutAngleDeg(),
        totalGussets,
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
        bm.maxAllowedDepthMm(),
        roofSheath.sheetsRequired(),
        roofSheath.purchasedAreaM2(),
        roofSheath.netCoveredAreaM2(),
        roofSheath.wasteAreaM2(),
        roofSheath.wastePercent(),
        purlinWarning(calc),
        RoofFinishPlanSupport.buildTrimAndGutteringNotes(params, calc),
        RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance(
            params.roofingMaterial(), calc.roofPitchDegrees()));
  }

  private static String buildGambrelInstructions(
      ShedParameters params, ShedCalculationResult calc) {
    TimberFramePlan roofTimber = calc.roofTimberPlan();
    SheetMaterialPlan roofSheath = calc.roofSheathingPlan();
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    int pairs = calc.rafterMemberCount() / 2;
    int widthMm = (int) Math.round(params.widthMeters() * 1000.0);
    int lowerRunMm = (int) Math.round(widthMm * GAMBREL_LOWER_RUN_RATIO);
    int lowerRiseMm =
        (int)
            Math.round(
                lowerRunMm * Math.tan(Math.toRadians(RoofPlanCalculator.GAMBREL_LOWER_PITCH_DEG)));
    int totalRiseMm = (int) Math.round(calc.roofRiseM() * 1000.0);
    int lowerCutMm = (int) Math.round(calc.rafterCutLengthM() * 1000.0);
    int upperCutMm = (int) Math.round(calc.secondaryRafterLengthM() * 1000.0);
    int collarSpanMm = (int) Math.round(widthMm * GAMBREL_COLLAR_RATIO);
    int totalGussets = pairs * 6;
    double knuckleMitreDeg =
        (RoofPlanCalculator.GAMBREL_LOWER_PITCH_DEG - RoofPlanCalculator.GAMBREL_UPPER_PITCH_DEG)
            / 2.0;

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Build %d Barn (Gambrel) trusses (60 deg lower / 20 deg upper slopes, %.2fm rise,"
            + " %.2fm clear span) with 300mm (1 ft) overhang on all sides using %s C24 timber,"
            + " 18mm OSB3 decking, and %s."
            + STEPS_HEADING
            + "1. Snap a full-size Gambrel truss jig on the floor deck: baseline %dmm, knuckle"
            + " inset %dmm in from each outer edge, knuckle height %dmm up, and peak %dmm high at"
            + " centre. Screw scrap locator blocks around the outside to keep all %d trusses"
            + " identical.%n"
            + "2. Batch-cut gusseted lower (60 deg) rafters (%d x %dmm) with a %.1f deg top"
            + " knuckle mitre (140 deg interior joint) and upper (20 deg) rafters (%d x %dmm)"
            + " with %.1f deg mitre/plumb cuts at BOTH ends. %s%n"
            + "3. Assemble each truss flat in the jig: glue and fix %d x 12-18mm OSB/ply gusset"
            + " plates (~350x200mm) on BOTH faces of all 3 joints (2 knuckles + 1 peak = 6/truss,"
            + " min. 6 screws/nails per leg) and fit %dmm horizontal collar ties across knuckles.%n"
            + "4. Stand and brace gable end trusses first (add infill studs at %dmm centres). Lift"
            + " intermediate trusses at %dmm centres onto hurricane clips, fit a full-length ridge"
            + " board, %d eaves blocking noggins (%dmm), and diagonal wind bracing.%n"
            + "5. Fit fascias/bargeboards, lay %d x 18mm OSB3 sheets cleanly across lower and upper"
            + " slopes (bevel knuckle seam, 3mm gaps), and waterproof. %s"
            + NOTES_HEADING
            + "- Gambrel angles: Lower 60.0 deg | Upper 20.0 deg | Knuckle mitre %.1f deg both"
            + " pieces | Peak plumb %.1f deg | Collar tie %dmm.%n"
            + "- Roof timber stock: %s | cut length: %.2fm | offcuts reused: %.2fm | waste: %.2fm"
            + " (%.1f%%).%n"
            + "- Birdsmouth spec: %dmm from end | %.1f deg seat / %.1f deg plumb | %dmm deep"
            + " (%dmm vert x %dmm seat, max %dmm).%n"
            + "- Roof sheathing: %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 /"
            + " %.1f%%).%s%s%s",
        pairs,
        calc.roofRiseM(),
        calc.roofClearSpanM(),
        calc.rafterSection().displayLabel(),
        params.roofingMaterial(),
        widthMm,
        lowerRunMm,
        lowerRiseMm,
        totalRiseMm,
        pairs,
        calc.rafterMemberCount(),
        lowerCutMm,
        knuckleMitreDeg,
        calc.rafterMemberCount(),
        upperCutMm,
        knuckleMitreDeg,
        birdsmouthSentence(bm, "the eaves tail end of each lower rafter"),
        totalGussets,
        collarSpanMm,
        params.studSpacingMm(),
        params.studSpacingMm(),
        roofTimber.totalNogginsRequired(),
        roofTimber.nogginLengthMm(),
        calc.osb18RoofSheets(),
        weatherproofingStep(params.roofingMaterial())
            + RoofFinishPlanSupport.buildTrimAndGutteringStep(params, calc),
        knuckleMitreDeg,
        RoofPlanCalculator.GAMBREL_UPPER_PITCH_DEG,
        collarSpanMm,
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
        bm.maxAllowedDepthMm(),
        roofSheath.sheetsRequired(),
        roofSheath.purchasedAreaM2(),
        roofSheath.netCoveredAreaM2(),
        roofSheath.wasteAreaM2(),
        roofSheath.wastePercent(),
        purlinWarning(calc),
        RoofFinishPlanSupport.buildTrimAndGutteringNotes(params, calc),
        RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance(
            params.roofingMaterial(), calc.roofPitchDegrees()));
  }

  private static String buildMonoPitchOrFlatInstructions(
      ShedParameters params, ShedCalculationResult calc) {
    TimberFramePlan roofTimber = calc.roofTimberPlan();
    SheetMaterialPlan roofSheath = calc.roofSheathingPlan();
    BirdsmouthSpec bm = calc.birdsmouthSpec();
    int spacingMm = params.studSpacingMm();
    String overhangPhrase =
        params.isLeanToRoof()
            ? "flush against the tall supporting wall (0mm overhang) with a 300mm (1 ft) overhang"
                + " on the low eaves and gable ends"
            : "a 300mm (1 ft) overhang on every side";
    String framingStep =
        params.isFlatRoof()
            ? String.format(
                Locale.ROOT,
                "Fix flat roof joists at %dmm centres with the calculated %.1f deg drainage fall"
                    + " along the %s and 300mm (1 ft) overhangs on every side; EPDM or liquid"
                    + " membrane is recommended for shallow flat-roof falls.",
                spacingMm,
                calc.roofPitchDegrees(),
                params.isFlatRoofAlongLength() ? "length" : "width")
            : params.isLeanToRoof()
                ? "Fix roof joists at "
                    + spacingMm
                    + "mm centres flush against the tall supporting wall (0mm overhang) with a"
                    + " 300mm (1 ft) overhang on the low eaves and gable ends, and fit solid"
                    + " blocking over the high and low plates."
                : "Fix roof joists at "
                    + spacingMm
                    + "mm centres with 300mm (1 ft) overhangs on every side, and fit solid blocking"
                    + " over the high and low plates.";

    return String.format(
        Locale.ROOT,
        OVERVIEW_HEADING
            + "Construct the %s (%.1f deg pitch, %.2fm rise, %.2fm clear span) with %s using %s"
            + " timber sized to UK C24 span tables, decked in 18mm OSB3 and finished with %s."
            + STEPS_HEADING
            + "1. Cut %d rafters/roof joists (%dm total ordered, %s) and %d eaves blocking noggins"
            + " (%dmm; %d from offcuts, %d from new stock) from %s.%n"
            + "2. %s%n"
            + "3. %s%n"
            + "4. Fix fascia and bargeboards flush with rafter tails, then install %d x 18mm OSB3"
            + " roof boards perpendicular to rafters with staggered joints and 3mm expansion gaps.%n"
            + "5. %s"
            + NOTES_HEADING
            + "- Roof timber stock: %s | cut length: %.2fm | offcuts reused: %.2fm | waste: %.2fm"
            + " (%.1f%%).%n"
            + "- Birdsmouth spec: %dmm from end | %.1f deg seat / %.1f deg plumb | %dmm deep"
            + " (%dmm vert x %dmm seat).%n"
            + "- Roof sheathing (%s): %d sheets (%.2f m2 bought vs %.2f m2 net; waste %.2f m2 /"
            + " %.1f%%).%s%s%s",
        params.roofType(),
        calc.roofPitchDegrees(),
        calc.roofRiseM(),
        calc.roofClearSpanM(),
        overhangPhrase,
        calc.rafterSection().displayLabel(),
        params.roofingMaterial(),
        calc.rafterMemberCount(),
        calc.roofTimberLinearMeters(),
        overhangPhrase,
        roofTimber.totalNogginsRequired(),
        roofTimber.nogginLengthMm(),
        roofTimber.nogginsFromOffcuts(),
        roofTimber.nogginsFromNewStock(),
        calc.rafterSection().displayLabel(),
        birdsmouthSentence(bm, "both ends of each rafter (over high and low wall plates)"),
        framingStep,
        calc.osb18RoofSheets(),
        weatherproofingStep(params.roofingMaterial())
            + RoofFinishPlanSupport.buildTrimAndGutteringStep(params, calc),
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
        overhangPhrase,
        roofSheath.sheetsRequired(),
        roofSheath.purchasedAreaM2(),
        roofSheath.netCoveredAreaM2(),
        roofSheath.wasteAreaM2(),
        roofSheath.wastePercent(),
        purlinWarning(calc),
        RoofFinishPlanSupport.buildTrimAndGutteringNotes(params, calc),
        RoofFinishPlanSupport.buildRoofingMaterialInstallGuidance(
            params.roofingMaterial(), calc.roofPitchDegrees()));
  }

  private static String birdsmouthSentence(BirdsmouthSpec bm, String location) {
    return String.format(
        Locale.ROOT,
        "Mark %d birdsmouth notch(es) at %s, %dmm from the end (300mm / 1 ft overhang): %.1f deg"
            + " seat cut (%dmm) and %.1f deg plumb heel cut (%dmm), %dmm deep (max 1/3 = %dmm).",
        bm.cutsPerRafter(),
        location,
        bm.distanceFromEndMm(),
        bm.seatCutAngleDeg(),
        bm.seatCutLengthMm(),
        bm.plumbCutAngleDeg(),
        bm.plumbCutDepthMm(),
        bm.perpendicularDepthMm(),
        bm.maxAllowedDepthMm());
  }

  private static String weatherproofingStep(String roofingMaterial) {
    String lower = roofingMaterial.toLowerCase(Locale.ROOT);
    String sheetStep = corrugatedSheetStep(lower);
    if (sheetStep != null) {
      return sheetStep;
    }
    if (lower.contains("epdm")) {
      return "Sweep the OSB3 deck clean, relax the EPDM rubber membrane for 30 minutes, bond with"
          + " water-based deck adhesive and contact edge adhesive, broom smooth, and fit drip"
          + " trims.";
    }
    if (lower.contains("metal")) {
      return "Lay breathable underlay, align box-profile metal sheets square to the eaves with a"
          + " 50mm drip overhang, lap one full corrugation, and fix with EPDM-washer screws.";
    }
    if (lower.contains("shingle")) {
      return "Fit an eaves starter strip, nail bitumen felt shingles upward with staggered tabs,"
          + " and finish the ridge cleanly with folded ridge capping shingles.";
    }
    if (lower.contains("liquid")) {
      return "Prime OSB3 board joints with reinforcing mesh tape, roll on an even first coat of"
          + " liquid roof membrane, allow to cure, and apply a second full waterproof coat.";
    }
    return "Roll heavy-duty bitumen felt horizontally from the eaves upward with minimum 150mm"
        + " overlaps, fix with galvanised clout nails and lap adhesive, and cap the ridge and"
        + " verges neatly.";
  }

  private static String corrugatedSheetStep(String lower) {
    if (lower.contains("bitumen")) {
      return "Lay corrugated bitumen sheets starting opposite the prevailing wind with 50–70mm"
          + " max eaves overhang, overlapping 1–2 corrugations on sides and 150–200mm on staggered"
          + " ends. Fix strictly through corrugation crests with bitumen-capped nails/EPDM screws"
          + " (~18–20/sheet), fit foam eaves filler strips, verge aprons, and ridge capping.";
    }
    if (lower.contains("polycarbonate")) {
      return "Lay corrugated polycarbonate sheets with the UV-protected side UP. Pre-drill 3–4mm"
          + " oversized expansion holes strictly through crests, insert crest support spacers, fix"
          + " lightly with EPDM buttons (do not overtighten), and seal only with"
          + " polycarbonate-safe neutral silicone/tape (never acetic silicone or PVC tape).";
    }
    if (lower.contains("fibre") || lower.contains("fiber") || lower.contains("cement")) {
      return "Wear an FFP3 silica-dust respirator and cut outdoors with a low-speed saw (NO angle"
          + " grinder). Mitre internal 4-sheet corners at 45 deg, pre-drill 2mm oversized holes"
          + " through crests of the 2nd & 5th corrugations, fix with EPDM-washer drive screws, fit"
          + " two-piece adjustable ridge caps, and ALWAYS use crawling boards.";
    }
    return null;
  }

  private static String purlinWarning(ShedCalculationResult calc) {
    return calc.requiresIntermediatePurlin()
        ? System.lineSeparator()
            + "- WARNING: Clear span exceeds single C24 stock span table limit — install an"
            + " intermediate purlin or central support beam."
        : "";
  }
}
