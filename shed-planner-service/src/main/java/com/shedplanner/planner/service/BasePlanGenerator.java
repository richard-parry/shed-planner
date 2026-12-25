package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.PlanMaterialResolver.KEY_MOT_SUBBASE;
import static com.shedplanner.planner.service.PlanMaterialResolver.KEY_STRUCTURAL_SCREWS;
import static com.shedplanner.planner.service.PlanMaterialResolver.addItem;
import static com.shedplanner.planner.service.PlanMaterialResolver.resolveCladdingKey;
import static com.shedplanner.planner.service.PlanMaterialResolver.roundUpQuarter;
import static com.shedplanner.planner.service.PlanMaterialResolver.toStageMaterial;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.domain.StageDiagram;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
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

    project.setFrontViewSvg(ShedElevationSvgBuilder.buildFrontViewSvg(params, calc));
    project.setSideViewSvg(ShedElevationSvgBuilder.buildSideViewSvg(params, calc));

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
      stage =
          new BuildStage(
              1,
              "Foundation & Base",
              StageInstructionBuilder.buildFoundationInstructions(params, calc));
      addSolidBaseMaterials(project, stage, params, calc, catalog);
    } else if (params.usesQuickJack() && calc.quickJackSpec() != null) {
      stage =
          new BuildStage(
              1,
              "Foundation & Base",
              StageInstructionBuilder.buildFoundationInstructions(params, calc));
      ShedCalculationResult.QuickJackSpec spec = calc.quickJackSpec();
      addItem(
          project,
          stage,
          catalog,
          QuickJackPlanCalculator.KEY_PILE,
          BigDecimal.valueOf(spec.totalJacks()));
      addItem(project, stage, catalog, spec.basePlateKey(), BigDecimal.valueOf(spec.totalJacks()));
      addItem(
          project,
          stage,
          catalog,
          QuickJackPlanCalculator.KEY_CORNER_BRACKET,
          BigDecimal.valueOf(spec.cornerBrackets()));
      if (spec.tBrackets() > 0) {
        addItem(
            project,
            stage,
            catalog,
            QuickJackPlanCalculator.KEY_T_BRACKET,
            BigDecimal.valueOf(spec.tBrackets()));
      }
      if (spec.crossBrackets() > 0) {
        addItem(
            project,
            stage,
            catalog,
            QuickJackPlanCalculator.KEY_CROSS_BRACKET,
            BigDecimal.valueOf(spec.crossBrackets()));
      }
    } else {
      stage =
          new BuildStage(
              1,
              "Foundation & Base",
              StageInstructionBuilder.buildFoundationInstructions(params, calc));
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

  private BuildStage buildFloorStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    BuildStage stage =
        new BuildStage(
            2,
            "Floor Framing & Decking",
            StageInstructionBuilder.buildFloorInstructions(params, calc));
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
    BuildStage stage =
        new BuildStage(
            3,
            "Wall Framing & 9mm OSB Sheathing",
            StageInstructionBuilder.buildWallInstructions(params, calc));
    addItem(
        project,
        stage,
        catalog,
        calc.wallStudSection().materialKey(),
        BigDecimal.valueOf(calc.wallTimberLinearMeters()));
    addItem(project, stage, catalog, "osb3_9mm", BigDecimal.valueOf(calc.osb9WallSheets()));
    if (calc.windowCount() > 0) {
      addItem(project, stage, catalog, "shed_window_600", BigDecimal.valueOf(calc.windowCount()));
    }
    stage.addDiagram(
        new StageDiagram(
            WallFace.FRONT.diagramTitle(),
            FORMAT_SVG,
            ShedDiagramBuilder.buildWallFramingSvg(params, calc, WallFace.FRONT)));
    stage.addDiagram(
        new StageDiagram(
            WallFace.BACK.diagramTitle(),
            FORMAT_SVG,
            ShedDiagramBuilder.buildWallFramingSvg(params, calc, WallFace.BACK)));
    stage.addDiagram(
        new StageDiagram(
            WallFace.LEFT_SIDE.diagramTitle(),
            FORMAT_SVG,
            ShedDiagramBuilder.buildWallFramingSvg(params, calc, WallFace.LEFT_SIDE)));
    stage.addDiagram(
        new StageDiagram(
            WallFace.RIGHT_SIDE.diagramTitle(),
            FORMAT_SVG,
            ShedDiagramBuilder.buildWallFramingSvg(params, calc, WallFace.RIGHT_SIDE)));
    return stage;
  }

  private BuildStage buildRoofStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    BuildStage stage =
        new BuildStage(
            4,
            "Roof Structure, 18mm OSB Decking & Weatherproofing",
            StageInstructionBuilder.buildRoofInstructions(params, calc));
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
    BuildStage stage =
        new BuildStage(
            5,
            "Breather Membrane & Exterior Cladding",
            StageInstructionBuilder.buildCladdingInstructions(params, calc));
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
