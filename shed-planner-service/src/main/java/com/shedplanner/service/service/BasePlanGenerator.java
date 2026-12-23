package com.shedplanner.service.service;

import static com.shedplanner.service.service.PlanMaterialResolver.KEY_MOT_SUBBASE;
import static com.shedplanner.service.service.PlanMaterialResolver.KEY_STRUCTURAL_SCREWS;
import static com.shedplanner.service.service.PlanMaterialResolver.addItem;
import static com.shedplanner.service.service.PlanMaterialResolver.resolveCladdingKey;
import static com.shedplanner.service.service.PlanMaterialResolver.roundUpQuarter;
import static com.shedplanner.service.service.PlanMaterialResolver.toStageMaterial;

import com.shedplanner.service.domain.BuildStage;
import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.domain.StageDiagram;
import com.shedplanner.service.repository.CatalogMaterialRepository;
import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Generates parameter-driven materials, build stages, and SVG diagrams using UK C24 span tables and
 * the admin-maintained supplier/material catalog.
 */
@Component
@RequiredArgsConstructor
public class BasePlanGenerator {

  private static final String FORMAT_SVG = "SVG";

  private final CatalogMaterialRepository catalogMaterialRepository;

  public void populateStarterPlan(ShedProject project) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    Map<String, CatalogMaterial> catalog =
        catalogMaterialRepository.findAll().stream()
            .collect(
                Collectors.toMap(
                    CatalogMaterial::getMaterialKey, Function.identity(), (a, b) -> a));

    BuildStage foundation = buildFoundationStage(project, params, calc, catalog);
    BuildStage floor = buildFloorStage(project, params, calc, catalog);
    BuildStage walls = buildWallStage(project, params, calc, catalog);
    BuildStage roof = buildRoofStage(project, params, calc, catalog);
    BuildStage cladding = buildCladdingStage(project, params, calc, catalog);

    project.addStage(foundation);
    project.addStage(floor);
    project.addStage(walls);
    project.addStage(roof);
    project.addStage(cladding);

    addItem(
        project,
        null,
        catalog,
        KEY_STRUCTURAL_SCREWS,
        BigDecimal.valueOf(calc.structuralScrewBoxes()));
    long halfBoxes = Math.max(1, calc.structuralScrewBoxes() / 2);
    long remaining = Math.max(1, calc.structuralScrewBoxes() - halfBoxes);
    walls.addMaterial(
        toStageMaterial(catalog, KEY_STRUCTURAL_SCREWS, BigDecimal.valueOf(halfBoxes)));
    roof.addMaterial(
        toStageMaterial(catalog, KEY_STRUCTURAL_SCREWS, BigDecimal.valueOf(remaining)));
  }

  private BuildStage buildFoundationStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    BuildStage stage;
    if (params.isSolidBase()) {
      stage = new BuildStage(1, "Foundation & Base", buildSolidBaseInstructions(params, calc));
      addSolidBaseMaterials(project, stage, params, calc, catalog);
    } else {
      String supportType = params.usesGroundScrews() ? "ground screws" : "concrete pier pillars";
      var alt =
          params.prefersMoreGroundSupports()
              ? calc.deeperTimberOption()
              : calc.moreSupportsOption();
      String instructions =
          String.format(
              Locale.ROOT,
              "Non-solid base (%s) for %.1fm x %.1fm shed. Mark out %d bearer rows with %d %s "
                  + "per row (%d total) to carry 100x100mm bearer beams. Active strategy: %s (%s joists, %.2fm clear span). "
                  + "Alternative: %s uses %d supports with %s joists (%.2fm clear span).",
              params.baseMaterial(),
              params.widthMeters(),
              params.lengthMeters(),
              calc.activeBearerRows(),
              calc.supportsPerBearer(),
              supportType,
              calc.activeGroundSupports(),
              calc.selectedFloorOption().label(),
              calc.selectedFloorOption().section().displayLabel(),
              calc.selectedFloorOption().clearSpanM(),
              alt.label(),
              alt.totalSupports(),
              alt.section().displayLabel(),
              alt.clearSpanM());
      stage = new BuildStage(1, "Foundation & Base", instructions);
      String supportKey = params.usesGroundScrews() ? "ground_screw" : "foundation_pillar";
      addItem(project, stage, catalog, supportKey, BigDecimal.valueOf(calc.activeGroundSupports()));
      addItem(
          project,
          stage,
          catalog,
          "bearer_timber_100x100",
          BigDecimal.valueOf(calc.bearerLinearMeters()));
    }
    stage.addDiagram(
        new StageDiagram(
            "Foundation & Support Layout",
            FORMAT_SVG,
            ShedDiagramBuilder.buildFoundationSvg(params, calc)));
    return stage;
  }

  private void addSolidBaseMaterials(
      ShedProject project,
      BuildStage stage,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String lowerBase = params.baseMaterial().toLowerCase(Locale.ROOT);
    double area = calc.floorAreaM2();
    BigDecimal subbaseTonnes = roundUpQuarter(area * 0.10 * 2.0);
    if (lowerBase.contains("concrete")) {
      addItem(project, stage, catalog, "concrete_mix", roundUpQuarter(area * 0.10));
      addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes);
    } else if (lowerBase.contains("grid")) {
      addItem(
          project,
          stage,
          catalog,
          "plastic_grid_500",
          BigDecimal.valueOf((long) Math.ceil(area / 0.25)));
      addItem(project, stage, catalog, "pea_gravel", roundUpQuarter(area * 0.05 * 1.6));
      addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes);
    } else if (lowerBase.contains("gravel")) {
      addItem(project, stage, catalog, "pea_gravel", roundUpQuarter(area * 0.08 * 1.6));
      addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes);
    } else {
      addItem(
          project,
          stage,
          catalog,
          "paving_slab_600",
          BigDecimal.valueOf((long) Math.ceil(area / 0.36)));
      addItem(project, stage, catalog, "sharp_sand", roundUpQuarter(area * 0.04 * 1.6));
      addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes);
    }
    addItem(project, stage, catalog, "dpc_roll", BigDecimal.ONE);
  }

  private String buildSolidBaseInstructions(ShedParameters params, ShedCalculationResult calc) {
    return String.format(
        Locale.ROOT,
        "Solid base (%s) covering %.2f m2. Excavate, compact MOT Type 1 sub-base, level the top surface, "
            + "and lay DPC beneath floor framing. If opting for an elevated timber base instead: "
            + "Option A (%s) needs %d supports with %s joists; Option B (%s) needs %d supports with %s joists.",
        params.baseMaterial(),
        calc.floorAreaM2(),
        calc.deeperTimberOption().label(),
        calc.deeperTimberOption().totalSupports(),
        calc.deeperTimberOption().section().displayLabel(),
        calc.moreSupportsOption().label(),
        calc.moreSupportsOption().totalSupports(),
        calc.moreSupportsOption().section().displayLabel());
  }

  private BuildStage buildFloorStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String deckSummary =
        params.usesFlooringBoards22mm()
            ? calc.flooring22Boards() + " x 22mm P5 T&G flooring boards"
            : calc.osb18FloorSheets() + " x 18mm OSB3 sheets";
    String instructions =
        String.format(
            Locale.ROOT,
            "Construct floor deck at %dmm centres using %d joists (%s, %d m linear incl. rim joists) and %d hangers. "
                + "Selected floor option: %s. Support comparison: Deeper Timber (%s, %d supports) vs More Supports (%s, %d supports). "
                + "Decking quantities (incl. 10%% waste): %d x 18mm OSB3 sheets (2440x1220mm) OR %d x 22mm flooring boards (2400x600mm). "
                + "BOM includes %s.",
            params.studSpacingMm(),
            calc.floorJoistCount(),
            calc.selectedFloorOption().section().displayLabel(),
            calc.floorJoistLinearMeters(),
            calc.joistHangerCount(),
            calc.selectedFloorOption().label(),
            calc.deeperTimberOption().section().displayLabel(),
            calc.deeperTimberOption().totalSupports(),
            calc.moreSupportsOption().section().displayLabel(),
            calc.moreSupportsOption().totalSupports(),
            calc.osb18FloorSheets(),
            calc.flooring22Boards(),
            deckSummary);
    BuildStage stage = new BuildStage(2, "Floor Framing & Decking", instructions);
    addItem(
        project,
        stage,
        catalog,
        calc.selectedFloorOption().section().materialKey(),
        BigDecimal.valueOf(calc.floorJoistLinearMeters()));
    addItem(project, stage, catalog, "joist_hangers", BigDecimal.valueOf(calc.joistHangerCount()));
    if (params.usesFlooringBoards22mm()) {
      addItem(
          project, stage, catalog, "flooring_22mm", BigDecimal.valueOf(calc.flooring22Boards()));
    } else {
      addItem(project, stage, catalog, "osb3_18mm", BigDecimal.valueOf(calc.osb18FloorSheets()));
    }
    stage.addDiagram(
        new StageDiagram(
            "Floor Joist & Decking Plan",
            FORMAT_SVG,
            ShedDiagramBuilder.buildFloorFramingSvg(params, calc)));
    return stage;
  }

  private BuildStage buildWallStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String instructions =
        String.format(
            Locale.ROOT,
            "Frame walls for %.1fm x %.1fm x %.1fm shed at %dmm stud centres using %s studs "
                + "(selected from footprint & spacing: 2x2 / 2x3 / 2x4 sizing rule). "
                + "Cut %d studs plus sole/double top plates and noggins (%d m linear total), square corners, "
                + "and sheath %.2f m2 net wall/gable area with %d x 9mm OSB3 sheets (2440x1220mm, incl. 10%% waste).",
            params.widthMeters(),
            params.lengthMeters(),
            params.heightMeters(),
            params.studSpacingMm(),
            calc.wallStudSection().displayLabel(),
            calc.wallStudCount(),
            calc.wallTimberLinearMeters(),
            calc.netWallAreaM2(),
            calc.osb9WallSheets());
    BuildStage stage = new BuildStage(3, "Wall Framing & 9mm OSB Sheathing", instructions);
    addItem(
        project,
        stage,
        catalog,
        calc.wallStudSection().materialKey(),
        BigDecimal.valueOf(calc.wallTimberLinearMeters()));
    addItem(project, stage, catalog, "osb3_9mm", BigDecimal.valueOf(calc.osb9WallSheets()));
    stage.addDiagram(
        new StageDiagram(
            "Wall Frame Elevation",
            FORMAT_SVG,
            ShedDiagramBuilder.buildWallFramingSvg(params, calc)));
    return stage;
  }

  private BuildStage buildRoofStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String purlinNote =
        calc.requiresIntermediatePurlin()
            ? " Clear span exceeds single C24 stock span table limit — install an intermediate purlin/support beam."
            : "";
    String instructions =
        String.format(
            Locale.ROOT,
            "Build %s (%.1f deg pitch, %.2fm rise, %.2fm clear rafter span) using %s timber per UK C24 span tables "
                + "(%d rafters, %d m linear incl. ridge/ties/150mm overhangs). Deck %.2f m2 roof with %d x 18mm OSB3 boards "
                + "(incl. 10%% waste) and weatherproof with %s.%s",
            params.roofType(),
            calc.roofPitchDegrees(),
            calc.roofRiseM(),
            calc.roofClearSpanM(),
            calc.rafterSection().displayLabel(),
            calc.rafterMemberCount(),
            calc.roofTimberLinearMeters(),
            calc.roofAreaM2(),
            calc.osb18RoofSheets(),
            params.roofingMaterial(),
            purlinNote);
    BuildStage stage =
        new BuildStage(4, "Roof Structure, 18mm OSB Decking & Weatherproofing", instructions);
    addItem(
        project,
        stage,
        catalog,
        calc.rafterSection().materialKey(),
        BigDecimal.valueOf(calc.roofTimberLinearMeters()));
    addItem(project, stage, catalog, "osb3_18mm", BigDecimal.valueOf(calc.osb18RoofSheets()));
    addItem(
        project,
        stage,
        catalog,
        calc.roofCoveringKey(),
        BigDecimal.valueOf(calc.roofCoveringQuantity()));
    addItem(project, stage, catalog, "roof_consumables", BigDecimal.ONE);
    stage.addDiagram(
        new StageDiagram(
            "Roof Profile & Framing",
            FORMAT_SVG,
            ShedDiagramBuilder.buildRoofProfileSvg(params, calc)));
    return stage;
  }

  private BuildStage buildCladdingStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String instructions =
        String.format(
            Locale.ROOT,
            "Wrap the 9mm OSB3 sheathing with %d roll(s) of breathable wall membrane (lap joints 150mm). "
                + "Fix %d m2 of %s cladding (net wall/gable area %.2f m2 plus overlap/cutting waste) "
                + "using %d pack(s) of stainless annular ring nails.",
            calc.breatherMembraneRolls(),
            calc.claddingAreaM2(),
            params.cladding(),
            calc.netWallAreaM2(),
            calc.claddingNailPacks());
    BuildStage stage = new BuildStage(5, "Breather Membrane & Exterior Cladding", instructions);
    addItem(
        project,
        stage,
        catalog,
        "breather_membrane",
        BigDecimal.valueOf(calc.breatherMembraneRolls()));
    addItem(
        project,
        stage,
        catalog,
        resolveCladdingKey(params.cladding()),
        BigDecimal.valueOf(calc.claddingAreaM2()));
    addItem(
        project, stage, catalog, "cladding_nails", BigDecimal.valueOf(calc.claddingNailPacks()));
    stage.addDiagram(
        new StageDiagram(
            "Wall Build-Up & Cladding Section",
            FORMAT_SVG,
            ShedDiagramBuilder.buildCladdingSectionSvg(params, calc)));
    return stage;
  }
}
