package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.PlanMaterialResolver.addItem;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.service.RoofPlanCalculator.RoofCalc;
import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Computes roof trim (fascia/bargeboard/drip edge) and guttering quantities, materials, cut-list
 * entries, and installation guidance for sheet roofing options.
 */
final class RoofFinishPlanSupport {

  static final String KEY_FASCIA_BARGEBOARD = "roof_fascia_bargeboard";
  static final String KEY_EDGE_DRIP_TRIM = "roof_edge_drip_trim";
  static final String KEY_GUTTER_LENGTH = "roof_gutter_length";
  static final String KEY_GUTTER_BRACKETS = "roof_gutter_brackets";
  static final String KEY_DOWNPIPE_KIT = "roof_downpipe_kit";

  private static final String STAGE_ROOF = "Stage 4: Roof";
  private static final double FASCIA_LENGTH_M = 2.4;
  private static final double DRIP_TRIM_LENGTH_M = 2.5;
  private static final double GUTTER_LENGTH_M = 2.0;
  private static final double GUTTER_BRACKET_SPACING_M = 0.75;
  private static final double BRACKETS_PER_PACK = 6.0;
  private static final double FASCIA_WASTE = 1.10;
  private static final double DRIP_WASTE = 1.08;
  private static final double MIN_SHEET_PITCH_DEG = 5.0;

  private RoofFinishPlanSupport() {}

  record RoofFinishCalc(
      int fasciaLengths2400,
      int dripTrimLengths2500,
      int gutterRuns,
      int gutterLengths2000,
      int gutterBracketPacks,
      int downpipeKits,
      double totalPerimeterM,
      double eavesRunLengthM) {
    static final RoofFinishCalc NONE = new RoofFinishCalc(0, 0, 0, 0, 0, 0, 0.0, 0.0);
  }

  static RoofFinishCalc calculate(ShedParameters params, RoofCalc roof) {
    boolean trim = params.includeRoofTrim();
    boolean gutter = params.includeGuttering();
    if (!trim && !gutter) {
      return RoofFinishCalc.NONE;
    }
    double eavesTrimTotalM = params.isLeanToRoof() ? roof.roofLengthM() : 2.0 * roof.roofLengthM();
    double totalPerimeterM = eavesTrimTotalM + computeGableSlopeTotalM(roof);
    int fasciaLengths = trim ? countLengths(totalPerimeterM, FASCIA_WASTE, FASCIA_LENGTH_M) : 0;
    int dripLengths = trim ? countLengths(totalPerimeterM, DRIP_WASTE, DRIP_TRIM_LENGTH_M) : 0;
    int gutterRuns = gutter ? (roof.isMonoPitch() ? 1 : 2) : 0;
    int gutterLengths = gutterRuns * countLengths(roof.roofLengthM(), 1.0, GUTTER_LENGTH_M);
    int bracketPacks = computeGutterBracketPacks(gutterRuns, roof.roofLengthM());
    return new RoofFinishCalc(
        fasciaLengths,
        dripLengths,
        gutterRuns,
        gutterLengths,
        bracketPacks,
        gutterRuns,
        totalPerimeterM,
        roof.roofLengthM());
  }

  private static int countLengths(double runM, double wasteFactor, double stockM) {
    return Math.max(1, (int) Math.ceil(runM * wasteFactor / stockM));
  }

  private static int computeGutterBracketPacks(int gutterRuns, double roofLengthM) {
    if (gutterRuns <= 0) {
      return 0;
    }
    int bracketsNeeded =
        gutterRuns * Math.max(3, (int) Math.ceil(roofLengthM / GUTTER_BRACKET_SPACING_M) + 1);
    return Math.max(1, (int) Math.ceil(bracketsNeeded / BRACKETS_PER_PACK));
  }

  static BigDecimal addMaterials(
      ShedProject project,
      BuildStage stage,
      Map<String, CatalogMaterial> catalog,
      ShedParameters params,
      ShedCalculationResult calc) {
    RoofFinishCalc rf = calc.roofFinishCalc();
    BigDecimal cost = BigDecimal.ZERO;
    if (params.includeRoofTrim() && rf.fasciaLengths2400() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  KEY_FASCIA_BARGEBOARD,
                  BigDecimal.valueOf(rf.fasciaLengths2400())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  KEY_EDGE_DRIP_TRIM,
                  BigDecimal.valueOf(rf.dripTrimLengths2500())));
    }
    if (params.includeGuttering() && rf.gutterLengths2000() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  KEY_GUTTER_LENGTH,
                  BigDecimal.valueOf(rf.gutterLengths2000())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  KEY_GUTTER_BRACKETS,
                  BigDecimal.valueOf(rf.gutterBracketPacks())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  KEY_DOWNPIPE_KIT,
                  BigDecimal.valueOf(rf.downpipeKits())));
    }
    return cost;
  }

  static void addCutListItems(
      List<CutListItemDto> items, ShedParameters params, ShedCalculationResult calc) {
    RoofFinishCalc rf = calc.roofFinishCalc();
    if (params.includeRoofTrim() && rf.fasciaLengths2400() > 0) {
      items.add(
          new CutListItemDto(
              STAGE_ROOF,
              "Fascia & Bargeboard Trim",
              "22x150mm Treated Timber",
              rf.fasciaLengths2400(),
              "2400mm stock lengths (mitre corners)",
              String.format(Locale.ROOT, "%.1fm perimeter incl. 10%% waste", rf.totalPerimeterM()),
              "Fix flush to rafter tails before drip trims & gutter brackets; seal cut ends."));
      items.add(
          new CutListItemDto(
              STAGE_ROOF,
              "Roof Drip & Verge Edge Trim",
              "uPVC / Metal Edge Trim",
              rf.dripTrimLengths2500(),
              "2500mm stock lengths",
              "Standard stock lengths (8% waste)",
              "Overlap drip trims by 50mm over fascia face to direct rainwater into guttering."));
    }
    if (params.includeGuttering() && rf.gutterLengths2000() > 0) {
      items.add(
          new CutListItemDto(
              STAGE_ROOF,
              "Eaves Guttering (" + rf.gutterRuns() + " run(s))",
              "76mm Half-Round uPVC",
              rf.gutterLengths2000(),
              String.format(Locale.ROOT, "%.2fm per run (2000mm lengths)", rf.eavesRunLengthM()),
              rf.gutterBracketPacks()
                  + " bracket/union pack(s) + "
                  + rf.downpipeKits()
                  + " downpipe kit(s)",
              "Set 1:350 fall toward running outlet; space fascia brackets <=750mm apart."));
    }
  }

  static String buildTrimAndGutteringStep(ShedParameters params, ShedCalculationResult calc) {
    RoofFinishCalc rf = calc.roofFinishCalc();
    StringBuilder sb = new StringBuilder();
    if (params.includeRoofTrim()) {
      sb.append(
          String.format(
              Locale.ROOT,
              " Roof trim: fix %d x 2.4m treated fascia/bargeboard lengths flush to rafter tails"
                  + " and gable verges, mitre corners cleanly, brush cut-end preservative, and"
                  + " cap edges with %d x 2.5m drip/verge trims overlapping 50mm downward.",
              rf.fasciaLengths2400(),
              rf.dripTrimLengths2500()));
    }
    if (params.includeGuttering()) {
      sb.append(
          String.format(
              Locale.ROOT,
              " Guttering: snap a 1:350 downward fall string line along %d eaves run(s) (%.2fm"
                  + " each), screw fascia brackets at <=750mm centres, clip in %d x 2.0m"
                  + " half-round gutter lengths with stop-ends and lubricated rubber union seals,"
                  + " and fit %d downpipe kit(s) discharging into a water butt or soakaway clear of"
                  + " the shed base.",
              rf.gutterRuns(),
              rf.eavesRunLengthM(),
              rf.gutterLengths2000(),
              rf.downpipeKits()));
    }
    return sb.toString();
  }

  static String buildTrimAndGutteringNotes(ShedParameters params, ShedCalculationResult calc) {
    RoofFinishCalc rf = calc.roofFinishCalc();
    StringBuilder sb = new StringBuilder();
    if (params.includeRoofTrim()) {
      sb.append(
          String.format(
              Locale.ROOT,
              "%n- Roof trim: %.1fm perimeter — %d x 2.4m fascia/bargeboard lengths & %d x 2.5m"
                  + " drip/verge trims included.",
              rf.totalPerimeterM(),
              rf.fasciaLengths2400(),
              rf.dripTrimLengths2500()));
    }
    if (params.includeGuttering()) {
      sb.append(
          String.format(
              Locale.ROOT,
              "%n- Guttering: %d eaves run(s) (%.2fm each) — %d x 2.0m gutters, %d bracket pack(s),"
                  + " %d downpipe kit(s). Keep roof covering overhanging 30–50mm into gutter.",
              rf.gutterRuns(),
              rf.eavesRunLengthM(),
              rf.gutterLengths2000(),
              rf.gutterBracketPacks(),
              rf.downpipeKits()));
    }
    return sb.toString();
  }

  static String buildRoofingMaterialInstallGuidance(String roofingMaterial, double pitchDeg) {
    String lower = roofingMaterial == null ? "" : roofingMaterial.toLowerCase(Locale.ROOT);
    String pitchWarning =
        pitchDeg < MIN_SHEET_PITCH_DEG && isCorrugatedSheet(lower)
            ? String.format(
                Locale.ROOT,
                "%n- PITCH WARNING: %.1f deg is below the typical 5 deg minimum for corrugated"
                    + " sheets — seal end/side laps with butyl tape or consider EPDM/liquid.",
                pitchDeg)
            : "";
    if (lower.contains("bitumen")) {
      return System.lineSeparator()
          + "- Bitumen sheet installation: Lay opposite the prevailing wind; keep eaves overhang"
          + " to 50–70mm max (prevents droop in warm sun); overlap 1–2 corrugations on sides and"
          + " 150–200mm on staggered ends; nail/screw strictly through corrugation CRESTS (~18–20"
          + " bitumen-capped nails/screws per sheet); fit foam eaves filler strips, verge aprons,"
          + " and ridge capping; lubricate saw blade with silicone/WD-40 when cutting."
          + pitchWarning;
    }
    if (lower.contains("polycarbonate")) {
      return System.lineSeparator()
          + "- Polycarbonate sheet installation: Install with the UV-PROTECTED face UP (check"
          + " protective film print); pre-drill holes 3–4mm OVERSIZED for thermal expansion"
          + " strictly through crests; insert corrugated crest support spacers and EPDM fixing"
          + " buttons without overtightening; seal ONLY with polycarbonate-compatible neutral"
          + " silicone/tape (NEVER acetic silicone or PVC tape); cut with a fine-tooth plastic"
          + " blade supported cleanly to prevent cracking."
          + pitchWarning;
    }
    if (lower.contains("fibre") || lower.contains("fiber") || lower.contains("cement")) {
      return System.lineSeparator()
          + "- Fibre cement sheet installation (SAFETY): Wear an FFP3 silica-dust respirator and"
          + " cut outdoors with a low-speed saw/score-and-snap (NEVER use a high-speed angle"
          + " grinder). Mitre internal 4-sheet overlap corners at 45 deg so sheets sit flat."
          + " Pre-drill 2mm oversized holes through the crests of the 2nd & 5th corrugations"
          + " (never hammer/punch). Fix with EPDM-washer drive screws, fit two-piece adjustable"
          + " ridge capping (plus butyl lap strips if pitch <15 deg), and ALWAYS use crawling"
          + " boards — never walk directly on sheets."
          + pitchWarning;
    }
    return "";
  }

  private static boolean isCorrugatedSheet(String lower) {
    return lower.contains("bitumen")
        || lower.contains("polycarbonate")
        || lower.contains("fibre")
        || lower.contains("fiber")
        || lower.contains("cement");
  }

  private static double computeGableSlopeTotalM(RoofCalc roof) {
    if (roof.isMonoPitch()) {
      return 2.0 * roof.rafterCutLengthM();
    }
    return roof.secondaryRafterLengthM() > 0.0
        ? 4.0 * (roof.rafterCutLengthM() + roof.secondaryRafterLengthM())
        : 4.0 * roof.rafterCutLengthM();
  }
}
