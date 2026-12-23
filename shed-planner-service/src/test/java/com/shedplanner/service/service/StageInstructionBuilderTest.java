package com.shedplanner.service.service;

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
            "2x4", "9mm OSB3 sheathing", "Wall timber stock:", "from offcuts", "Wall sheathing:");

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
        .contains("gusseted lower (60 deg)", "felt shingles");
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
        .contains("tongue-and-groove shiplap");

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
  }

  private void assertStructured(String text) {
    assertThat(text.replace("\r\n", "\n"))
        .contains(
            "Overview:\n", "\n\nStep-by-Step Guide:\n1. ", "\n\nDesign & Material Notes:\n- ");
    assertThat(text.length()).isLessThan(4000);
  }
}
