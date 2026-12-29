package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.PlanMaterialResolver.addItem;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.domain.StageDiagram;
import com.shedplanner.planner.dto.CutListItemDto;
import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.service.ShedCalculationResult.InsulationCalc;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds Stage 6 insulation/vapour-barrier/lining materials, instructions, cut list, and SVG. */
final class InsulationPlanSupport {

  private static final String STAGE_LABEL = "Stage 6: Insulation & Lining";

  private InsulationPlanSupport() {}

  /**
   * Appends Stage 6 (Insulation, Vapour Barrier &amp; Internal Lining) to the project when
   * configured.
   *
   * <p>Returns immediately if {@link ShedInsulationSpec#hasInsulationOrLining()} is {@code false}.
   * Otherwise creates {@link BuildStage} 6 with step-by-step instructions, resolves and sums costs
   * for PIR boards, vapour barrier membrane, foil insulation tape, and internal lining sheets via
   * {@code PlanMaterialResolver.addItem}, records the rounded {@link PreviewCostCategoryDto} entry,
   * attaches the section SVG diagram, and adds the stage to {@code project}.
   *
   * @param project shed project receiving the build stage and material items
   * @param params validated shed parameters containing the {@link ShedInsulationSpec}
   * @param calc precomputed structural and insulation quantity calculations
   * @param catalog lookup map of catalog materials keyed by material key
   * @param breakdown mutable cost breakdown list to append the insulation/lining category total
   */
  static void buildStageIfNeeded(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown) {
    ShedInsulationSpec ins = params.insulationSpec();
    if (!ins.hasInsulationOrLining()) {
      return;
    }
    InsulationCalc ic = calc.insulationCalc();
    BuildStage stage =
        new BuildStage(
            6,
            "Insulation, Vapour Barrier & Internal Lining",
            buildInstructions(ins, ic, calc.wallStudSection().depthMm()));
    BigDecimal cost = BigDecimal.ZERO;
    if (ins.isInsulated() && ic.pirBoards() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  ins.pirMaterialKey(),
                  BigDecimal.valueOf(ic.pirBoards())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "vapour_barrier_membrane",
                  BigDecimal.valueOf(ic.vclRolls())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "foil_insulation_tape",
                  BigDecimal.valueOf(ic.foilTapeRolls())));
    }
    if (ins.hasLining() && ic.liningSheets() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  ins.liningMaterialKey(),
                  BigDecimal.valueOf(ic.liningSheets())));
    }
    breakdown.add(
        new PreviewCostCategoryDto("Insulation & Lining", cost.setScale(2, RoundingMode.HALF_UP)));
    stage.addDiagram(
        new StageDiagram(
            "Insulated Wall & Lining Build-Up", "SVG", buildSectionSvg(params, calc, ins)));
    project.addStage(stage);
  }

  /**
   * Appends Stage 6 cut-list entries for PIR insulation boards and internal lining panels when
   * applicable.
   *
   * <p>Skips processing if {@link ShedInsulationSpec#hasInsulationOrLining()} is {@code false}.
   * When insulated with positive PIR board count, adds a 2400x1200mm foil-faced PIR cut-list item;
   * when lined with positive sheet count, adds an internal lining item sized {@code 2400x600mm} for
   * T&amp;G OSB18 or {@code 2440x1220mm} for other linings.
   *
   * @param items mutable cut-list collection to append Stage 6 items to
   * @param params shed parameters providing the insulation and lining specification
   * @param calc calculation result providing computed PIR board and lining sheet counts
   */
  static void addCutListItems(
      List<CutListItemDto> items, ShedParameters params, ShedCalculationResult calc) {
    ShedInsulationSpec ins = params.insulationSpec();
    if (!ins.hasInsulationOrLining()) {
      return;
    }
    InsulationCalc ic = calc.insulationCalc();
    if (ins.isInsulated() && ic.pirBoards() > 0) {
      items.add(
          new CutListItemDto(
              STAGE_LABEL,
              "PIR Insulation Boards (" + ins.scope() + ")",
              ins.thicknessMm() + "mm Foil-Faced PIR",
              ic.pirBoards(),
              "2400x1200mm cut friction-fit between studs/joists",
              "Standard stock sheets (10% waste)",
              "Maintain 25mm cold-roof air gap above roof insulation; tape all joints with foil tape."));
    }
    if (ins.hasLining() && ic.liningSheets() > 0) {
      boolean tgBoard = ShedInsulationSpec.LINING_TG_OSB_18.equals(ins.internalLining());
      items.add(
          new CutListItemDto(
              STAGE_LABEL,
              "Internal Lining Panels",
              ins.internalLining(),
              ic.liningSheets(),
              tgBoard ? "2400x600mm" : "2440x1220mm",
              "Standard stock sheets (10% waste)",
              "Screw through vapour control layer into timber studs at 200mm edge / 400mm field."));
    }
  }

  /**
   * Builds the multi-section Stage 6 installation guide text.
   *
   * <p>Assembles an overview paragraph from {@link #buildOverview(ShedInsulationSpec)}, numbered
   * installation steps from {@link #appendSteps(StringBuilder, ShedInsulationSpec, InsulationCalc,
   * int)}, and design/material summary notes reporting net areas and 10%-waste material counts.
   *
   * @param ins insulation and lining specification
   * @param ic calculated insulation and lining areas and material quantities
   * @param studDepthMm depth of wall studs in millimetres for friction-fit cavity guidance
   * @return formatted multi-line Stage 6 instructions string
   */
  private static String buildInstructions(
      ShedInsulationSpec ins, InsulationCalc ic, int studDepthMm) {
    StringBuilder sb = new StringBuilder(640);
    sb.append("Overview:\n").append(buildOverview(ins)).append("\n\nStep-by-Step Guide:\n");
    appendSteps(sb, ins, ic, studDepthMm);
    sb.append("\nDesign & Material Notes:\n");
    if (ins.isInsulated()) {
      sb.append(
          String.format(
              Locale.ROOT,
              "- Insulated area (%s): %.1f m2 net | %d PIR sheets incl. 10%% cutting waste.%n",
              ins.scope(),
              ic.insulatedAreaM2(),
              ic.pirBoards()));
    }
    if (ins.hasLining()) {
      sb.append(
          String.format(
              Locale.ROOT,
              "- Internal lining area: %.1f m2 net | %d x %s incl. 10%% cutting waste.",
              ic.liningAreaM2(),
              ic.liningSheets(),
              ins.internalLining()));
    }
    return sb.toString();
  }

  /**
   * Formats the one-sentence Stage 6 overview describing the selected insulation and lining scope.
   *
   * <p>Handles three combinations: both PIR insulation and internal lining, PIR insulation with
   * vapour control layer only, or internal lining only (mentioning ceiling coverage when roof
   * insulation scope applies).
   *
   * @param ins insulation and lining specification
   * @return concise Stage 6 overview sentence
   */
  private static String buildOverview(ShedInsulationSpec ins) {
    if (ins.isInsulated() && ins.hasLining()) {
      return String.format(
          Locale.ROOT,
          "Insulate %s with %dmm foil-faced PIR rigid boards, seal with a continuous vapour control"
              + " layer, and finish internally with %s.",
          ins.scope(),
          ins.thicknessMm(),
          ins.internalLining());
    }
    if (ins.isInsulated()) {
      return String.format(
          Locale.ROOT,
          "Insulate %s with %dmm foil-faced PIR rigid boards and seal joints with foil tape and a"
              + " polythene vapour control layer.",
          ins.scope(),
          ins.thicknessMm());
    }
    return String.format(
        Locale.ROOT,
        "Line the interior walls%s with %s boards for a clean, durable internal finish.",
        ins.insulatesRoof() ? " and ceiling" : "",
        ins.internalLining());
  }

  /**
   * Appends numbered Stage 6 installation steps to the instruction builder.
   *
   * <p>When insulated, appends Step 1 (friction-fitting PIR boards between studs/joists with a 25mm
   * roof ventilation gap) and Step 2 (sealing seams with foil tape and stapling the vapour control
   * layer). When lined, appends the next sequential step (3 if insulated, 1 otherwise) for fixing
   * internal lining sheets.
   *
   * @param sb target {@link StringBuilder} receiving the numbered steps
   * @param ins insulation and lining specification
   * @param ic calculated material quantities (PIR boards, foil tape rolls, VCL rolls, lining
   *     sheets)
   * @param studDepthMm wall stud cavity depth in millimetres
   */
  private static void appendSteps(
      StringBuilder sb, ShedInsulationSpec ins, InsulationCalc ic, int studDepthMm) {
    if (ins.isInsulated()) {
      sb.append(
              String.format(
                  Locale.ROOT,
                  "1. Cut %d x %dmm PIR board(s) slightly oversize for a snug friction fit between"
                      + " %dmm framing cavities (leave a 25mm ventilation gap under roof decking).%n",
                  ic.pirBoards(),
                  ins.thicknessMm(),
                  studDepthMm))
          .append(
              String.format(
                  Locale.ROOT,
                  "2. Seal every board seam with %d roll(s) of aluminium foil tape and staple %d"
                      + " roll(s) of polythene vapour control layer across the warm face with"
                      + " 150mm taped overlaps.%n",
                  ic.foilTapeRolls(),
                  ic.vclRolls()));
    }
    if (ins.hasLining()) {
      sb.append(ins.isInsulated() ? 3 : 1)
          .append(
              String.format(
                  Locale.ROOT,
                  ". Fix %d sheet(s)/board(s) of %s tightly into studs and rafters, trimming cleanly"
                      + " around door and window reveals with corner bead trims.%n",
                  ic.liningSheets(),
                  ins.internalLining()));
    }
  }

  /**
   * Generates an SVG cross-section diagram illustrating the insulated wall and internal lining
   * build-up.
   *
   * <p>Renders layered rectangles from interior to exterior (internal lining, vapour control layer,
   * PIR insulation/cavity, 9mm OSB3, breather membrane, and finish-coloured cladding) with numbered
   * legend labels and a footer summarizing scope, stud cavity depth, and finish colour.
   *
   * @param params shed parameters supplying cladding name and finish colour/hex styling
   * @param calc calculation result supplying wall stud depth
   * @param ins insulation and lining specification controlling labels and fill colours
   * @return complete SVG markup string for the Stage 6 section diagram
   */
  static String buildSectionSvg(
      ShedParameters params, ShedCalculationResult calc, ShedInsulationSpec ins) {
    String claddingHex = params.finishSpec().resolveCladdingHex(params.cladding());
    String pirText =
        ins.isInsulated()
            ? ins.thicknessMm() + "mm PIR Insulation + Foil Tape"
            : "Open stud cavity";
    String liningText = ins.hasLining() ? ins.internalLining() + " Lining" : "Unlined interior";
    String pirFill = ins.isInsulated() ? "#f6e05e" : "#edf2f7";
    String liningFill = ins.hasLining() ? "#e8d5b7" : "#f7fafc";
    return "<svg viewBox='0 0 280 154' xmlns='http://www.w3.org/2000/svg'>"
        + "<rect x='22' y='26' width='18' height='92' fill='"
        + liningFill
        + "' stroke='#4a5568'/>"
        + "<rect x='40' y='26' width='8' height='92' fill='#90cdf4' stroke='#2b6cb0'/>"
        + "<rect x='48' y='26' width='36' height='92' fill='"
        + pirFill
        + "' stroke='#8b5a2b'/>"
        + "<rect x='84' y='26' width='14' height='92' fill='#e2c799' stroke='#6b4423'/>"
        + "<rect x='98' y='26' width='8' height='92' fill='#63b3ed' stroke='#2b6cb0'/>"
        + "<rect x='106' y='26' width='20' height='92' fill='"
        + claddingHex
        + "' stroke='#2d3748'/>"
        + "<text x='136' y='44' font-size='8' fill='#1a202c'>1. "
        + UnitFormatSupport.escapeSvgText(liningText)
        + "</text><text x='136' y='60' font-size='8' fill='#2b6cb0'>2. Vapour Control Layer</text>"
        + "<text x='136' y='76' font-size='8' fill='#1a202c'>3. "
        + UnitFormatSupport.escapeSvgText(pirText)
        + "</text><text x='136' y='92' font-size='8' fill='#2d3748'>4. 9mm OSB3 + Membrane</text>"
        + "<text x='136' y='108' font-size='8' fill='#2d3748'>5. "
        + UnitFormatSupport.escapeSvgText(params.cladding())
        + "</text><text x='140' y='138' text-anchor='middle' font-size='8' fill='#1a202c'>"
        + UnitFormatSupport.escapeSvgText(
            String.format(
                Locale.ROOT,
                "Scope: %s | Stud cavity: %dmm | %s",
                ins.scope(),
                calc.wallStudSection().depthMm(),
                params.finishSpec().finishColour()))
        + "</text></svg>";
  }
}
