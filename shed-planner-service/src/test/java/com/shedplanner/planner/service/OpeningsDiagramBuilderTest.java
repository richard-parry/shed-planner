package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OpeningsDiagramBuilderTest {

  @Test
  void buildsSingleAndDoubleDoorConstructionDiagramsUnderLimit() {
    ShedParameters singleParams =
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
            false,
            "Width",
            "",
            "Single");
    ShedCalculationResult singleCalc = ShedPlanCalculator.calculate(singleParams);
    String singleSvg = OpeningsDiagramBuilder.buildDoorConstructionSvg(singleParams, singleCalc);
    assertValidSvg(singleSvg);
    assertThat(singleSvg)
        .contains(
            "1. Rough Opening Frame",
            "2. Ledged &amp; Braced Door",
            "850mm (2ft 9in)",
            "1900mm",
            "944mm header",
            "834x1885mm leaf (3mm gap)",
            "Braces slope UP from hinge",
            "Single Door on Front Center");

    ShedParameters doubleParams =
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
            "Front",
            "Double");
    ShedCalculationResult doubleCalc = ShedPlanCalculator.calculate(doubleParams);
    String doubleSvg = OpeningsDiagramBuilder.buildDoorConstructionSvg(doubleParams, doubleCalc);
    assertValidSvg(doubleSvg);
    assertThat(doubleSvg)
        .contains(
            "2. Twin Double Door Leaves",
            "1500mm (4ft 11in)",
            "2x 1594mm lintel",
            "2x ~740mm leaves + cover strip",
            "Shoot bolts + mirrored Z-braces",
            "Double Door on Front Center");
  }

  @Test
  void buildsWindowFrameDetailDiagramForWindowedAndWindowlessSheds() {
    ShedParameters windowed =
        new ShedParameters(
            2.4,
            3.6,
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
            "Single");
    String activeSvg =
        OpeningsDiagramBuilder.buildWindowFrameSvg(
            windowed, ShedPlanCalculator.calculate(windowed));
    assertValidSvg(activeSvg);
    assertThat(activeSvg)
        .contains(
            "1. 600x600mm Wall Opening",
            "2. Frame &amp; Drip Sill Section",
            "600mm (2ft)",
            "Drip flashing",
            "Glazing pane",
            "Inner/outer beads",
            "15 deg drip sill",
            "Membrane wrapped into reveal",
            "Active: 2x 600x600mm (2ft x 2ft) on Both Sides");

    ShedParameters windowless =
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
    String retrofitSvg =
        OpeningsDiagramBuilder.buildWindowFrameSvg(
            windowless, ShedPlanCalculator.calculate(windowless));
    assertValidSvg(retrofitSvg);
    assertThat(retrofitSvg).contains("Optional retrofit detail (current shed is windowless)");
  }

  @Test
  void appendsSingleAndDoubleElevationDoors() {
    StringBuilder single = new StringBuilder();
    OpeningsDiagramBuilder.appendElevationDoor(single, 121, false);
    assertThat(single.toString()).contains("width='38'", "cx='153'");

    StringBuilder dbl = new StringBuilder();
    OpeningsDiagramBuilder.appendElevationDoor(dbl, 110, true);
    assertThat(dbl.toString()).contains("width='60'", "x1='140'", "cx='136'", "cx='144'");

    StringBuilder stable = new StringBuilder();
    OpeningsDiagramBuilder.appendElevationDoor(stable, 121, false, true, "#243b2f");
    assertThat(stable.toString()).contains("fill='#243b2f'", "y1='90'", "y2='90'");

    ShedParameters stableParams =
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
            false,
            "Width",
            "",
            "Stable Door");
    String stableSvg =
        OpeningsDiagramBuilder.buildDoorConstructionSvg(
            stableParams, ShedPlanCalculator.calculate(stableParams));
    assertValidSvg(stableSvg);
    assertThat(stableSvg).contains("Split Stable (Dutch) Door", "Stable Door on Front Center");
  }

  private void assertValidSvg(String svg) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>");
    assertThat(svg.length()).isLessThan(32_000);
  }
}
