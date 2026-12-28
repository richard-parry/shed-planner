package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class StageInstructionBuilderTest {

  @Test
  void buildsStructuredInstructionsForNonSolidGroundScrewsApexFeatherEpdm() {
    ShedParameters params =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "Ground Screws",
            "Apex Roof",
            "Feather Board",
            "EPDM",
            400,
            "22mm Flooring Boards",
            "Deeper Timber Joists");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);

    String foundation = StageInstructionBuilder.buildFoundationInstructions(params, calc);
    assertStructured(foundation);
    assertThat(foundation)
        .contains(
            "ground screws",
            "8 total",
            "Bearer timber stock:",
            "waste",
            "Drive the galvanised ground screws",
            "Alternative: More Ground Supports uses 12 supports");

    String floor = StageInstructionBuilder.buildFloorInstructions(params, calc);
    assertStructured(floor);
    assertThat(floor)
        .contains(
            "D4 wood glue",
            "from offcuts",
            "Floor timber stock:",
            "18mm OSB3",
            "22mm flooring boards",
            "11 x 22mm");

    String walls = StageInstructionBuilder.buildWallInstructions(params, calc);
    assertStructured(walls);
    assertThat(walls)
        .contains(
            "2x4",
            "9mm OSB3 sheathing",
            "Wall timber stock:",
            "from offcuts",
            "Wall sheathing:",
            "ledged-and-braced door leaf",
            "sloping UP from the bottom hinge corner");

    String roof = StageInstructionBuilder.buildRoofInstructions(params, calc);
    assertStructured(roof);
    assertThat(roof)
        .contains(
            "300mm (1 ft) overhang",
            "birdsmouth notch(es)",
            "deg seat cut",
            "deg plumb heel cut",
            "Roof timber stock:",
            "ridge board",
            "full-size truss jig",
            "22.5 deg plumb peak cut",
            "BOTH faces (2 per truss)",
            "ceiling/eaves ties",
            "EPDM rubber membrane");
    assertThat(roof).doesNotContain("WARNING:");

    String cladding = StageInstructionBuilder.buildCladdingInstructions(params, calc);
    assertStructured(cladding);
    assertThat(cladding).contains("feather edge boards", "15% cutting/overlap waste", "40 m2");
  }

  @Test
  void buildsVariantsForAllBasesRoofsCoveringsAndCladdings() {
    ShedParameters concretePent =
        new ShedParameters(
            5.5,
            3.0,
            2.2,
            "Poured Concrete",
            "Pent Roof",
            "Metal",
            "Metal",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult concreteCalc = ShedPlanCalculator.calculate(concretePent);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(concretePent, concreteCalc))
        .contains("C25 ready-mix concrete", "no ground screws or pier pillars");
    assertThat(StageInstructionBuilder.buildFloorInstructions(concretePent, concreteCalc))
        .contains("Stagger sheet joints", "3mm expansion gap");
    assertThat(StageInstructionBuilder.buildWallInstructions(concretePent, concreteCalc))
        .contains("MUST be built taller", "opposite low eaves wall", "raked top plates");
    assertThat(StageInstructionBuilder.buildRoofInstructions(concretePent, concreteCalc))
        .contains(
            "2 birdsmouth notch(es) at both ends of each rafter",
            "300mm (1 ft) overhangs on every side",
            "box-profile metal sheets",
            "WARNING:",
            "intermediate purlin");
    assertThat(StageInstructionBuilder.buildCladdingInstructions(concretePent, concreteCalc))
        .contains("vertical box-profile metal cladding", "10% cutting/overlap waste");

    ShedParameters gridBarn =
        new ShedParameters(
            3.6,
            4.8,
            2.4,
            "Plastic Grids",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            600,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult gridCalc = ShedPlanCalculator.calculate(gridBarn);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(gridBarn, gridCalc))
        .contains("500x500mm interlocking plastic grids");
    assertThat(StageInstructionBuilder.buildRoofInstructions(gridBarn, gridCalc))
        .contains(
            "full-size Gambrel truss jig",
            "knuckle inset",
            "gusseted lower (60 deg)",
            "20.0 deg top knuckle mitre",
            "20.0 deg mitre/plumb cuts at BOTH ends",
            "6/truss",
            "collar ties",
            "felt shingles");
    assertThat(StageInstructionBuilder.buildRoofInstructions(gridBarn, gridCalc).length())
        .isLessThan(32_000);
    assertThat(StageInstructionBuilder.buildCladdingInstructions(gridBarn, gridCalc))
        .contains("loglap boards");

    ShedParameters gravelLean =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Gravel Base",
            "Lean-To",
            "Tongue and Groove",
            "Liquid Roof",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult gravelCalc = ShedPlanCalculator.calculate(gravelLean);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(gravelLean, gravelCalc))
        .contains("80mm of 20mm pea gravel");
    assertThat(StageInstructionBuilder.buildRoofInstructions(gravelLean, gravelCalc))
        .contains("liquid roof membrane");
    assertThat(StageInstructionBuilder.buildCladdingInstructions(gravelLean, gravelCalc))
        .contains("tongue-and-groove boards horizontally");

    ShedParameters slabsFelt =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult slabsCalc = ShedPlanCalculator.calculate(slabsFelt);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(slabsFelt, slabsCalc))
        .contains("600x600mm concrete paving slabs");
    assertThat(StageInstructionBuilder.buildRoofInstructions(slabsFelt, slabsCalc))
        .contains("heavy-duty bitumen felt");

    ShedParameters pillars =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "Elevated Timber Frame",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "More Ground Supports");
    ShedCalculationResult pillarsCalc = ShedPlanCalculator.calculate(pillars);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(pillars, pillarsCalc))
        .contains(
            "concrete pier pillars",
            "12 total",
            "Alternative: Deeper Timber Joists uses 8 supports");

    ShedParameters flatWin =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Length",
            "Front Left",
            true,
            "Width",
            "");
    ShedCalculationResult flatCalc = ShedPlanCalculator.calculate(flatWin);
    assertThat(StageInstructionBuilder.buildWallInstructions(flatWin, flatCalc))
        .contains(
            "2.4 deg drainage fall across the 3.6m length",
            "Front Left wall",
            "2 x 600x600mm window opening(s)",
            "15 deg sloped drip sill",
            "wrap breather membrane into reveals");

    ShedParameters doubleDoorParams =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Width",
            "Both Sides",
            "Double");
    ShedCalculationResult doubleCalc = ShedPlanCalculator.calculate(doubleDoorParams);
    String doubleWalls =
        StageInstructionBuilder.buildWallInstructions(doubleDoorParams, doubleCalc);
    assertStructured(doubleWalls);
    assertThat(doubleWalls)
        .contains(
            "double doorway (1500x1900mm)",
            "2x 1594mm lintel on edge",
            "twin ledged-and-braced door leaves",
            "central overlapping cover strip",
            "top/bottom shoot bolts");
    assertThat(StageInstructionBuilder.buildRoofInstructions(flatWin, flatCalc))
        .contains("flat roof joists", "2.4 deg drainage fall along the length");
    assertThat(StageInstructionBuilder.buildCladdingInstructions(flatWin, flatCalc))
        .contains("window reveals", "exterior silicone sealant");

    ShedParameters qjParams =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "QuickJack Pro (Soft Surfaces)",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "More Ground Supports");
    ShedCalculationResult qjCalc = ShedPlanCalculator.calculate(qjParams);
    String qjFoundation = StageInstructionBuilder.buildFoundationInstructions(qjParams, qjCalc);
    assertStructured(qjFoundation);
    assertThat(qjFoundation)
        .contains(
            "QuickJack Pro (Soft Surfaces)",
            "12 jacks (3 x 4 grid)",
            "4 Corner, 6 T-Bracket, 2 Cross Plate",
            "no separate 100x100mm bearer beams required",
            "200mm / 8in");

    ShedCalculationResult.QuickJackSpec overloadedSpec =
        new ShedCalculationResult.QuickJackSpec(
            4,
            2,
            2,
            4,
            0,
            0,
            4800.0,
            1200.0,
            QuickJackPlanCalculator.KEY_PLATE_12IN,
            "12\" (300mm) Base Plate",
            12,
            300,
            1000,
            true);
    ShedCalculationResult overloadedCalc =
        new ShedCalculationResult(
            qjCalc.floorAreaM2(),
            qjCalc.supportsPerBearer(),
            qjCalc.deeperTimberOption(),
            qjCalc.moreSupportsOption(),
            qjCalc.selectedFloorOption(),
            4,
            2,
            0,
            qjCalc.floorJoistCount(),
            qjCalc.floorJoistLinearMeters(),
            qjCalc.joistHangerCount(),
            qjCalc.osb18FloorSheets(),
            qjCalc.flooring22Boards(),
            qjCalc.wallStudSection(),
            qjCalc.wallStudCount(),
            qjCalc.wallTimberLinearMeters(),
            qjCalc.netWallAreaM2(),
            qjCalc.osb9WallSheets(),
            qjCalc.claddingAreaM2(),
            qjCalc.breatherMembraneRolls(),
            qjCalc.claddingNailPacks(),
            qjCalc.roofPitchDegrees(),
            qjCalc.roofRiseM(),
            qjCalc.roofClearSpanM(),
            qjCalc.roofAreaM2(),
            qjCalc.rafterSection(),
            qjCalc.rafterMemberCount(),
            qjCalc.roofTimberLinearMeters(),
            qjCalc.requiresIntermediatePurlin(),
            qjCalc.osb18RoofSheets(),
            qjCalc.roofCoveringKey(),
            qjCalc.roofCoveringQuantity(),
            qjCalc.structuralScrewBoxes(),
            qjCalc.roofLengthM(),
            qjCalc.rafterCutLengthM(),
            qjCalc.secondaryRafterLengthM(),
            qjCalc.wallHeightSpec(),
            qjCalc.birdsmouthSpec(),
            qjCalc.bearerTimberPlan(),
            qjCalc.floorTimberPlan(),
            qjCalc.wallTimberPlan(),
            qjCalc.roofTimberPlan(),
            qjCalc.floorDeckPlan(),
            qjCalc.wallSheathingPlan(),
            qjCalc.roofSheathingPlan(),
            qjCalc.windowCount(),
            overloadedSpec);
    assertThat(StageInstructionBuilder.buildFoundationInstructions(qjParams, overloadedCalc))
        .contains("WARNING:", "1000 kg");
  }

  private void assertStructured(String text) {
    assertThat(text.replace("\r\n", "\n"))
        .contains(
            "Overview:\n", "\n\nStep-by-Step Guide:\n1. ", "\n\nDesign & Material Notes:\n- ");
    assertThat(text.length()).isLessThan(32_000);
  }
}
