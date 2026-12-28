package com.shedplanner.planner.service;

import static com.shedplanner.planner.service.PlanMaterialResolver.KEY_MOT_SUBBASE;
import static com.shedplanner.planner.service.PlanMaterialResolver.KEY_STRUCTURAL_SCREWS;
import static com.shedplanner.planner.service.PlanMaterialResolver.addItem;
import static com.shedplanner.planner.service.PlanMaterialResolver.addTimberPlanItems;
import static com.shedplanner.planner.service.PlanMaterialResolver.resolveCladdingKey;
import static com.shedplanner.planner.service.PlanMaterialResolver.roundUpQuarter;
import static com.shedplanner.planner.service.PlanMaterialResolver.toStageMaterial;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.domain.StageDiagram;
import com.shedplanner.planner.dto.PreviewCostCategoryDto;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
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
    populateStarterPlanWithBreakdown(project);
  }

  public List<PreviewCostCategoryDto> populateStarterPlanWithBreakdown(ShedProject project) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    Map<String, CatalogMaterial> catalog =
        catalogMaterialRepository.findAll().stream()
            .collect(
                Collectors.toMap(
                    CatalogMaterial::getMaterialKey, Function.identity(), (a, b) -> a));

    project.setFrontViewSvg(ShedElevationSvgBuilder.buildFrontViewSvg(params, calc));
    project.setSideViewSvg(ShedElevationSvgBuilder.buildSideViewSvg(params, calc));

    List<PreviewCostCategoryDto> breakdown = new ArrayList<>(5);
    BuildStage foundation = buildFoundationStage(project, params, calc, catalog, breakdown);
    BuildStage floor = buildFloorStage(project, params, calc, catalog, breakdown);
    BuildStage walls = buildWallStage(project, params, calc, catalog, breakdown);
    BuildStage roof = buildRoofStage(project, params, calc, catalog, breakdown);
    BigDecimal screwCost =
        addItem(
            project,
            null,
            catalog,
            KEY_STRUCTURAL_SCREWS,
            BigDecimal.valueOf(calc.structuralScrewBoxes()));
    BuildStage cladding = buildCladdingStage(project, params, calc, catalog, breakdown, screwCost);

    project.addStage(foundation);
    project.addStage(floor);
    project.addStage(walls);
    project.addStage(roof);
    project.addStage(cladding);
    InsulationPlanSupport.buildStageIfNeeded(project, params, calc, catalog, breakdown);

    long halfBoxes = Math.max(1, calc.structuralScrewBoxes() / 2);
    long remaining = Math.max(1, calc.structuralScrewBoxes() - halfBoxes);
    walls.addMaterial(
        toStageMaterial(catalog, KEY_STRUCTURAL_SCREWS, BigDecimal.valueOf(halfBoxes)));
    roof.addMaterial(
        toStageMaterial(catalog, KEY_STRUCTURAL_SCREWS, BigDecimal.valueOf(remaining)));
    return List.copyOf(breakdown);
  }

  private BuildStage buildFoundationStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown) {
    BuildStage stage =
        new BuildStage(
            1,
            "Foundation & Base",
            StageInstructionBuilder.buildFoundationInstructions(params, calc));
    BigDecimal cost = BigDecimal.ZERO;
    if (params.isSolidBase()) {
      cost = cost.add(addSolidBaseMaterials(project, stage, params, calc, catalog));
    } else if (params.usesQuickJack() && calc.quickJackSpec() != null) {
      ShedCalculationResult.QuickJackSpec spec = calc.quickJackSpec();
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  QuickJackPlanCalculator.KEY_PILE,
                  BigDecimal.valueOf(spec.totalJacks())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  spec.basePlateKey(),
                  BigDecimal.valueOf(spec.totalJacks())));
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  QuickJackPlanCalculator.KEY_CORNER_BRACKET,
                  BigDecimal.valueOf(spec.cornerBrackets())));
      if (spec.tBrackets() > 0) {
        cost =
            cost.add(
                addItem(
                    project,
                    stage,
                    catalog,
                    QuickJackPlanCalculator.KEY_T_BRACKET,
                    BigDecimal.valueOf(spec.tBrackets())));
      }
      if (spec.crossBrackets() > 0) {
        cost =
            cost.add(
                addItem(
                    project,
                    stage,
                    catalog,
                    QuickJackPlanCalculator.KEY_CROSS_BRACKET,
                    BigDecimal.valueOf(spec.crossBrackets())));
      }
    } else {
      String supportKey = params.usesGroundScrews() ? "ground_screw" : "foundation_pillar";
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  supportKey,
                  BigDecimal.valueOf(calc.activeGroundSupports())));
      cost =
          cost.add(
              addTimberPlanItems(
                  project,
                  stage,
                  catalog,
                  "bearer_timber_100x100",
                  calc.bearerTimberPlan(),
                  calc.bearerLinearMeters()));
    }
    breakdown.add(
        new PreviewCostCategoryDto("Foundation & Base", cost.setScale(2, RoundingMode.HALF_UP)));
    stage.addDiagram(
        new StageDiagram(
            "Foundation & Support Layout",
            FORMAT_SVG,
            ShedDiagramBuilder.buildFoundationSvg(params, calc)));
    return stage;
  }

  private BigDecimal addSolidBaseMaterials(
      ShedProject project,
      BuildStage stage,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog) {
    String lowerBase = params.baseMaterial().toLowerCase(Locale.ROOT);
    double area = calc.floorAreaM2();
    BigDecimal subbaseTonnes = roundUpQuarter(area * 0.10 * 2.0);
    BigDecimal cost = BigDecimal.ZERO;
    if (lowerBase.contains("concrete")) {
      cost =
          cost.add(addItem(project, stage, catalog, "concrete_mix", roundUpQuarter(area * 0.10)));
      cost = cost.add(addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes));
    } else if (lowerBase.contains("grid")) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "plastic_grid_500",
                  BigDecimal.valueOf((long) Math.ceil(area / 0.25))));
      cost =
          cost.add(
              addItem(project, stage, catalog, "pea_gravel", roundUpQuarter(area * 0.05 * 1.6)));
      cost = cost.add(addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes));
    } else if (lowerBase.contains("gravel")) {
      cost =
          cost.add(
              addItem(project, stage, catalog, "pea_gravel", roundUpQuarter(area * 0.08 * 1.6)));
      cost = cost.add(addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes));
    } else {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "paving_slab_600",
                  BigDecimal.valueOf((long) Math.ceil(area / 0.36))));
      cost =
          cost.add(
              addItem(project, stage, catalog, "sharp_sand", roundUpQuarter(area * 0.04 * 1.6)));
      cost = cost.add(addItem(project, stage, catalog, KEY_MOT_SUBBASE, subbaseTonnes));
    }
    return cost.add(addItem(project, stage, catalog, "dpc_roll", BigDecimal.ONE));
  }

  private BuildStage buildFloorStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown) {
    BuildStage stage =
        new BuildStage(
            2,
            "Floor Framing & Decking",
            StageInstructionBuilder.buildFloorInstructions(params, calc));
    BigDecimal cost =
        addTimberPlanItems(
            project,
            stage,
            catalog,
            calc.selectedFloorOption().section().materialKey(),
            calc.floorTimberPlan(),
            calc.floorJoistLinearMeters());
    cost =
        cost.add(
            addItem(
                project,
                stage,
                catalog,
                "joist_hangers",
                BigDecimal.valueOf(calc.joistHangerCount())));
    if (params.usesFlooringBoards22mm()) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "flooring_22mm",
                  BigDecimal.valueOf(calc.flooring22Boards())));
    } else {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  "osb3_18mm",
                  BigDecimal.valueOf(calc.osb18FloorSheets())));
    }
    breakdown.add(
        new PreviewCostCategoryDto("Floor & Decking", cost.setScale(2, RoundingMode.HALF_UP)));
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
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown) {
    BuildStage stage =
        new BuildStage(
            3,
            "Wall Framing & 9mm OSB Sheathing",
            StageInstructionBuilder.buildWallInstructions(params, calc));
    BigDecimal cost =
        addTimberPlanItems(
            project,
            stage,
            catalog,
            calc.wallStudSection().materialKey(),
            calc.wallTimberPlan(),
            calc.wallTimberLinearMeters());
    cost =
        cost.add(
            addItem(
                project, stage, catalog, "osb3_9mm", BigDecimal.valueOf(calc.osb9WallSheets())));
    if (calc.windowCount() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  params.openingsConfig().windowType().materialKey(),
                  BigDecimal.valueOf(calc.windowCount())));
    }
    ShedDoorType doorType = params.parsedDoorType();
    if (doorType.hasExtraHardware()) {
      cost =
          cost.add(
              addItem(project, stage, catalog, doorType.hardwareMaterialKey(), BigDecimal.ONE));
    }
    if (params.hasUpvcOpenings()) {
      cost = cost.add(addItem(project, stage, catalog, "upvc_frame_fixings_kit", BigDecimal.ONE));
    }
    breakdown.add(
        new PreviewCostCategoryDto("Walls & Openings", cost.setScale(2, RoundingMode.HALF_UP)));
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
    stage.addDiagram(
        new StageDiagram(
            OpeningsDiagramBuilder.doorDiagramTitle(params),
            FORMAT_SVG,
            OpeningsDiagramBuilder.buildDoorConstructionSvg(params, calc)));
    stage.addDiagram(
        new StageDiagram(
            OpeningsDiagramBuilder.windowDiagramTitle(params),
            FORMAT_SVG,
            OpeningsDiagramBuilder.buildWindowFrameSvg(params, calc)));
    return stage;
  }

  private BuildStage buildRoofStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown) {
    BuildStage stage =
        new BuildStage(
            4,
            "Roof Structure, 18mm OSB Decking & Weatherproofing",
            StageInstructionBuilder.buildRoofInstructions(params, calc));
    BigDecimal cost =
        addTimberPlanItems(
            project,
            stage,
            catalog,
            calc.rafterSection().materialKey(),
            calc.roofTimberPlan(),
            calc.roofTimberLinearMeters());
    cost =
        cost.add(
            addItem(
                project, stage, catalog, "osb3_18mm", BigDecimal.valueOf(calc.osb18RoofSheets())));
    cost =
        cost.add(
            addItem(
                project,
                stage,
                catalog,
                calc.roofCoveringKey(),
                BigDecimal.valueOf(calc.roofCoveringQuantity())));
    cost = cost.add(addItem(project, stage, catalog, "roof_consumables", BigDecimal.ONE));
    cost = cost.add(RoofFinishPlanSupport.addMaterials(project, stage, catalog, params, calc));
    breakdown.add(
        new PreviewCostCategoryDto(
            "Roof & Weatherproofing", cost.setScale(2, RoundingMode.HALF_UP)));
    stage.addDiagram(
        new StageDiagram(
            "Roof Profile & Framing",
            FORMAT_SVG,
            ShedDiagramBuilder.buildRoofProfileSvg(params, calc)));
    String lowerRoof = params.roofType().toLowerCase(Locale.ROOT);
    if (lowerRoof.contains("barn") || lowerRoof.contains("gambrel")) {
      stage.addDiagram(
          new StageDiagram(
              "Barn (Gambrel) Truss Jig & Assembly",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildGambrelTrussSvg(params, calc)));
      stage.addDiagram(
          new StageDiagram(
              "Gambrel Knuckle & Peak Gusset Joint Detail",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildGambrelJointDetailSvg(params, calc)));
      stage.addDiagram(
          new StageDiagram(
              "Roof Truss Spacing & Bracing Plan",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildRoofLayoutPlanSvg(params, calc)));
    } else if (params.isFlatRoof() || lowerRoof.contains("pent") || lowerRoof.contains("lean")) {
      stage.addDiagram(
          new StageDiagram(
              "Birdsmouth Notch & Eaves Seat Detail",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(params, calc)));
    } else {
      stage.addDiagram(
          new StageDiagram(
              "Apex Truss Assembly & Gusset Detail",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildApexTrussSvg(params, calc)));
      stage.addDiagram(
          new StageDiagram(
              "Birdsmouth Notch & Eaves Seat Detail",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(params, calc)));
      stage.addDiagram(
          new StageDiagram(
              "Roof Truss Spacing & Bracing Plan",
              FORMAT_SVG,
              RoofTrussDiagramBuilder.buildRoofLayoutPlanSvg(params, calc)));
    }
    return stage;
  }

  private BuildStage buildCladdingStage(
      ShedProject project,
      ShedParameters params,
      ShedCalculationResult calc,
      Map<String, CatalogMaterial> catalog,
      List<PreviewCostCategoryDto> breakdown,
      BigDecimal structuralScrewCost) {
    BuildStage stage =
        new BuildStage(
            5,
            "Breather Membrane & Exterior Cladding",
            StageInstructionBuilder.buildCladdingInstructions(params, calc));
    BigDecimal cost =
        addItem(
            project,
            stage,
            catalog,
            "breather_membrane",
            BigDecimal.valueOf(calc.breatherMembraneRolls()));
    cost =
        cost.add(
            addItem(
                project,
                stage,
                catalog,
                resolveCladdingKey(params.cladding()),
                BigDecimal.valueOf(calc.claddingAreaM2())));
    cost =
        cost.add(
            addItem(
                project,
                stage,
                catalog,
                "cladding_nails",
                BigDecimal.valueOf(calc.claddingNailPacks())));
    if (params.finishSpec().requiresCoatingTins() && calc.finishCoatingTins() > 0) {
      cost =
          cost.add(
              addItem(
                  project,
                  stage,
                  catalog,
                  params.finishSpec().coatingMaterialKey(),
                  BigDecimal.valueOf(calc.finishCoatingTins())));
    }
    cost = cost.add(structuralScrewCost);
    breakdown.add(
        new PreviewCostCategoryDto("Cladding & Fixings", cost.setScale(2, RoundingMode.HALF_UP)));
    stage.addDiagram(
        new StageDiagram(
            "Wall Build-Up & Cladding Section",
            FORMAT_SVG,
            ShedDiagramBuilder.buildCladdingSectionSvg(params, calc)));
    return stage;
  }
}
