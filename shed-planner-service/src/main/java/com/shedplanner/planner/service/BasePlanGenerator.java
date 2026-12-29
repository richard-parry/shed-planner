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

  /**
   * Populates a {@link ShedProject} with calculated elevation SVGs, materials, build stages, and
   * stage diagrams.
   *
   * <p>Used by project creation and regeneration flows when the caller does not need the per-stage
   * cost breakdown returned. Delegates to {@link #populateStarterPlanWithBreakdown(ShedProject)}
   * and discards the returned summary list.
   *
   * @param project the target shed project whose parameters drive the generated starter plan
   */
  public void populateStarterPlan(ShedProject project) {
    populateStarterPlanWithBreakdown(project);
  }

  /**
   * Computes a complete starter build plan for {@code project} and returns its category cost
   * breakdown.
   *
   * <p>Used both when persisting full project plans and when previewing itemized stage costs.
   * Extracts {@link ShedParameters}, evaluates structural quantities via {@link
   * ShedPlanCalculator#calculate(ShedParameters)}, indexes all catalog materials by key, generates
   * front and side elevation SVGs, builds stages 1 through 5 (plus Stage 6 insulation via {@link
   * InsulationPlanSupport#buildStageIfNeeded} when configured), allocates structural screw boxes
   * across wall and roof stages, and returns an immutable list of rounded category cost totals.
   *
   * @param project the target shed project to populate with SVGs, materials, and build stages
   * @return an unmodifiable list of {@link PreviewCostCategoryDto} totals per build stage
   */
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

  /**
   * Builds Stage 1 (Foundation &amp; Base) with instructions, foundation materials, cost entry, and
   * layout SVG.
   *
   * <p>Branches on foundation mode: solid bases delegate to {@link #addSolidBaseMaterials};
   * QuickJack foundations add pile, base plate, corner, T, and cross brackets from {@link
   * ShedCalculationResult#quickJackSpec()}; and pier/ground-screw bases add {@code ground_screw} or
   * {@code foundation_pillar} supports plus {@code bearer_timber_100x100} stock lengths. Appends a
   * rounded {@code "Foundation & Base"} entry to {@code breakdown} and attaches the foundation
   * layout diagram.
   *
   * @param project the shed project accumulating material items
   * @param params normalized shed dimensions and configuration parameters
   * @param calc precomputed structural quantities and foundation specifications
   * @param catalog catalog materials keyed by {@code materialKey}
   * @param breakdown mutable list receiving this stage's rounded cost category summary
   * @return the populated Stage 1 {@link BuildStage}
   */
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

  /**
   * Adds material quantities for solid-base foundation types (concrete slab, plastic grid, gravel,
   * or paving slabs) and returns their combined estimated cost.
   *
   * <p>Derives MOT Type 1 subbase tonnage from floor area ({@code area * 0.10 * 2.0} rounded up to
   * the nearest quarter tonne), selects base-specific materials by matching {@code
   * params.baseMaterial()} against {@code "concrete"}, {@code "grid"}, {@code "gravel"}, or
   * defaulting to 600mm paving slabs on sharp sand, and always includes one {@code dpc_roll} damp
   * proof course roll.
   *
   * @param project the shed project receiving merged material line items
   * @param stage Stage 1 receiving stage-level material entries
   * @param params normalized shed parameters specifying the base material type
   * @param calc precomputed structural quantities including {@code floorAreaM2}
   * @param catalog catalog materials keyed by {@code materialKey}
   * @return the total estimated material cost for the solid base
   */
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

  /**
   * Builds Stage 2 (Floor Framing &amp; Decking) with joist timber, hangers, decking boards, cost
   * summary, and floor plan SVG.
   *
   * <p>Adds stock-length floor joists via {@link PlanMaterialResolver#addTimberPlanItems} using the
   * selected floor section material key, adds {@code joist_hangers}, and chooses either {@code
   * flooring_22mm} tongue-and-groove boards or {@code osb3_18mm} sheets based on {@code
   * params.usesFlooringBoards22mm()}. Records a rounded {@code "Floor & Decking"} category entry in
   * {@code breakdown} and attaches the floor framing SVG diagram.
   *
   * @param project the shed project accumulating material items
   * @param params normalized shed parameters
   * @param calc precomputed floor joist, hanger, and decking quantities
   * @param catalog catalog materials keyed by {@code materialKey}
   * @param breakdown mutable list receiving this stage's rounded cost category summary
   * @return the populated Stage 2 {@link BuildStage}
   */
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

  /**
   * Builds Stage 3 (Wall Framing &amp; 9mm OSB Sheathing) with wall timber, sheathing, openings,
   * cost summary, and framing/opening SVGs.
   *
   * <p>Adds wall stud/plate stock lengths via {@link PlanMaterialResolver#addTimberPlanItems},
   * {@code osb3_9mm} wall sheathing sheets, window units when {@code calc.windowCount() > 0},
   * optional door hardware when {@code params.parsedDoorType().hasExtraHardware()}, and {@code
   * upvc_frame_fixings_kit} when uPVC openings are selected. Records a rounded {@code "Walls &
   * Openings"} entry in {@code breakdown} and attaches SVG diagrams for all four wall faces plus
   * door and window construction details.
   *
   * @param project the shed project accumulating material items
   * @param params normalized shed parameters including door, window, and wall configuration
   * @param calc precomputed wall timber, sheathing, and opening counts
   * @param catalog catalog materials keyed by {@code materialKey}
   * @param breakdown mutable list receiving this stage's rounded cost category summary
   * @return the populated Stage 3 {@link BuildStage}
   */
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

  /**
   * Builds Stage 4 (Roof Structure, 18mm OSB Decking &amp; Weatherproofing) with roof materials,
   * cost summary, and roof-type-specific SVGs.
   *
   * <p>Adds rafter/truss timber stock lengths, {@code osb3_18mm} roof decking sheets, the resolved
   * roof covering material, {@code roof_consumables}, and optional trim/guttering via {@link
   * RoofFinishPlanSupport#addMaterials}. Appends a rounded {@code "Roof & Weatherproofing"} entry
   * to {@code breakdown} and attaches the roof profile SVG plus truss/birdsmouth/layout diagrams
   * tailored to barn/gambrel, flat/pent/lean-to, or apex roof styles.
   *
   * @param project the shed project accumulating material items
   * @param params normalized shed parameters including roof style and finish options
   * @param calc precomputed roof timber, decking, and covering quantities
   * @param catalog catalog materials keyed by {@code materialKey}
   * @param breakdown mutable list receiving this stage's rounded cost category summary
   * @return the populated Stage 4 {@link BuildStage}
   */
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

  /**
   * Builds Stage 5 (Breather Membrane &amp; Exterior Cladding) with cladding materials, fixings,
   * optional coating tins, cost summary, and wall section SVG.
   *
   * <p>Adds {@code breather_membrane} rolls, the cladding material resolved via {@link
   * PlanMaterialResolver#resolveCladdingKey(String)}, {@code cladding_nails} packs, and wood finish
   * coating tins when required by {@code params.finishSpec()}. Includes {@code structuralScrewCost}
   * in the {@code "Cladding & Fixings"} category total in {@code breakdown} and attaches the
   * cladding section SVG diagram.
   *
   * @param project the shed project accumulating material items
   * @param params normalized shed parameters including cladding and exterior finish
   * @param calc precomputed membrane, cladding area, nail pack, and coating tin quantities
   * @param catalog catalog materials keyed by {@code materialKey}
   * @param breakdown mutable list receiving this stage's rounded cost category summary
   * @param structuralScrewCost precomputed cost of structural screws added to this stage's cost
   *     bucket
   * @return the populated Stage 5 {@link BuildStage}
   */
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
