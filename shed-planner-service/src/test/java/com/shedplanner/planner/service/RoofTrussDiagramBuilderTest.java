package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RoofTrussDiagramBuilderTest {

  @Test
  void generatesCompactTrussJointBirdsmouthAndLayoutSvgs() {
    ShedParameters apex =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult apexCalc = ShedPlanCalculator.calculate(apex);

    String apexTruss = RoofTrussDiagramBuilder.buildApexTrussSvg(apex, apexCalc);
    assertValidSvg(apexTruss, "22.5 deg peak cut");
    assertThat(apexTruss)
        .contains("OSB gusset both faces", "Ceiling/eaves tie: 3000mm", "Apex Trusses", "D4 glue");

    String apexLayout = RoofTrussDiagramBuilder.buildRoofLayoutPlanSvg(apex, apexCalc);
    assertValidSvg(apexLayout, "trusses @ 400mm centres");
    assertThat(apexLayout).contains("diagonal wind bracing").doesNotContain("knuckle lines");

    String apexBirdsmouth = RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(apex, apexCalc);
    assertValidBirdsmouthSvg(apexBirdsmouth, "Apex Roof");

    ShedParameters flat =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult flatCalc = ShedPlanCalculator.calculate(flat);
    assertValidBirdsmouthSvg(
        RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(flat, flatCalc), "Flat Roof");

    ShedParameters barn =
        new ShedParameters(
            3.6,
            4.8,
            2.4,
            "Paving Slabs",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            600,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult barnCalc = ShedPlanCalculator.calculate(barn);

    String gambrelTruss = RoofTrussDiagramBuilder.buildGambrelTrussSvg(barn, barnCalc);
    assertValidSvg(gambrelTruss, "Gambrel Trusses");
    assertThat(gambrelTruss)
        .contains(
            "Jig baseline: 3600mm",
            "Inset 450mm",
            "Knuckle:",
            "Peak:",
            "Collar tie: 2700mm",
            "60°",
            "20°",
            "6/truss");

    String gambrelJoint = RoofTrussDiagramBuilder.buildGambrelJointDetailSvg(barn, barnCalc);
    assertValidSvg(gambrelJoint, "KNUCKLE JOINT");
    assertThat(gambrelJoint)
        .contains(
            "20.0° mitre cut on both ends",
            "140° interior angle",
            "PEAK JOINT",
            "20.0° plumb cut both rafters",
            "D4 wood glue");

    String barnLayout = RoofTrussDiagramBuilder.buildRoofLayoutPlanSvg(barn, barnCalc);
    assertValidSvg(barnLayout, "trusses @ 600mm centres");
    assertThat(barnLayout).contains("knuckle lines (blue)");

    ShedParameters pent =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Pent Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult pentCalc = ShedPlanCalculator.calculate(pent);
    String pentBirdsmouth = RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(pent, pentCalc);
    assertValidBirdsmouthSvg(pentBirdsmouth, "2 notch(es) per rafter");
    assertValidBirdsmouthSvg(
        RoofTrussDiagramBuilder.buildBirdsmouthDetailSvg(barn, barnCalc), "Barn (Gambrel)");
  }

  private void assertValidBirdsmouthSvg(String svg, String expectedToken) {
    assertValidSvg(svg, expectedToken);
    assertThat(svg)
        .contains(
            "viewBox='0 0 280 174'",
            "108.0,86.0",
            "Top Plates",
            "Birdsmouth Notch",
            "Max 1/3 depth",
            "Seat:",
            "Plumb:",
            "Dashed = 1/3 max depth",
            "Overhang:",
            "1/3 of rafter depth");
  }

  private void assertValidSvg(String svg, String expectedToken) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>").contains(expectedToken);
    assertThat(svg.length()).isLessThan(32_000);
  }
}
