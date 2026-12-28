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
            "Double Doors on Front Center");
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
            "Active: 2x 600x600mm Fixed on Both Sides");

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

  @Test
  void buildsPrefabricatedUpvcAndPreHungDoorInstallationDiagrams() {
    ShedParameters upvcSingle = buildParams(2.4, "uPVC Single Door", false, "uPVC Fixed");
    ShedCalculationResult upvcSingleCalc = ShedPlanCalculator.calculate(upvcSingle);
    String singleSvg = OpeningsDiagramBuilder.buildDoorConstructionSvg(upvcSingle, upvcSingleCalc);
    assertValidSvg(singleSvg);
    assertThat(OpeningsDiagramBuilder.doorDiagramTitle(upvcSingle))
        .isEqualTo("Door Opening & Pre-Hung uPVC Door Installation");
    assertThat(singleSvg)
        .contains(
            "1. Rough Opening (+20mm)",
            "2. Pre-Hung uPVC Door Install",
            "920mm (3ft)",
            "1950mm",
            "10mm gap/side",
            "Level DPC threshold",
            "Pre-hung unit + cill on neutral silicone",
            "Bridge packers @ screws + toe-and-heel",
            "Packers + low-exp foam + toe-and-heel")
        .doesNotContain("Ledged", "Z-braces", "Braces slope UP");

    ShedParameters frenchUpvc = buildParams(3.0, "uPVC Double French Doors", false, "uPVC Fixed");
    String frenchUpvcSvg =
        OpeningsDiagramBuilder.buildDoorConstructionSvg(
            frenchUpvc, ShedPlanCalculator.calculate(frenchUpvc));
    assertValidSvg(frenchUpvcSvg);
    assertThat(OpeningsDiagramBuilder.doorDiagramTitle(frenchUpvc))
        .isEqualTo("Door Opening & Pre-Hung uPVC Door Installation");
    assertThat(frenchUpvcSvg)
        .contains(
            "1. Rough Opening (+20mm)",
            "2. Pre-Hung uPVC French Install",
            "1520mm (5ft)",
            "1950mm",
            "Pre-hung unit + cill on neutral silicone")
        .doesNotContain("Ledged", "Z-braces", "Twin Double Door Leaves");

    ShedParameters frenchTimber = buildParams(3.0, "Double French Doors (Timber)", false, "Fixed");
    String frenchTimberSvg =
        OpeningsDiagramBuilder.buildDoorConstructionSvg(
            frenchTimber, ShedPlanCalculator.calculate(frenchTimber));
    assertValidSvg(frenchTimberSvg);
    assertThat(OpeningsDiagramBuilder.doorDiagramTitle(frenchTimber))
        .isEqualTo("Door Opening & Pre-Hung Door Installation");
    assertThat(frenchTimberSvg)
        .contains(
            "2. Pre-Hung French Door Install",
            "Pre-hung glazed frame + DPC threshold",
            "Plumb equal diagonals + shim hinges + seal")
        .doesNotContain("Ledged", "Z-braces");

    ShedParameters bifold24 =
        buildParams(3.2, "uPVC Bi-Fold Doors (2.4m Full Opening)", false, "uPVC Opening");
    String bifold24Svg =
        OpeningsDiagramBuilder.buildDoorConstructionSvg(
            bifold24, ShedPlanCalculator.calculate(bifold24));
    assertValidSvg(bifold24Svg);
    assertThat(bifold24Svg)
        .contains(
            "1. Structural Opening (+20mm)",
            "2. Pre-Hung uPVC Bi-Fold Install",
            "2420mm (7ft 11in)",
            "4x jack studs",
            "Level DPC (&lt;2mm)",
            "3-panel pre-hung track + level DPC (&lt;2mm)")
        .doesNotContain("Ledged", "Z-braces");

    ShedParameters bifold30 =
        buildParams(4.0, "uPVC Bi-Fold Doors (3.0m Wide Full Opening)", false, "uPVC Opening");
    String bifold30Svg =
        OpeningsDiagramBuilder.buildDoorConstructionSvg(
            bifold30, ShedPlanCalculator.calculate(bifold30));
    assertValidSvg(bifold30Svg);
    assertThat(bifold30Svg)
        .contains(
            "3020mm (9ft 11in)",
            "4-panel pre-hung track + level DPC (&lt;2mm)",
            "Pack every screw + low-exp foam + toe-and-heel")
        .doesNotContain("Ledged", "Z-braces");
  }

  @Test
  void buildsPrefabricatedUpvcWindowInstallationDiagrams() {
    ShedParameters upvcFixed = buildParams(2.4, "Single Door", true, "uPVC Fixed");
    String fixedSvg =
        OpeningsDiagramBuilder.buildWindowFrameSvg(
            upvcFixed, ShedPlanCalculator.calculate(upvcFixed));
    assertValidSvg(fixedSvg);
    assertThat(OpeningsDiagramBuilder.windowDiagramTitle(upvcFixed))
        .isEqualTo("Window Opening & Pre-Hung uPVC Window Installation");
    assertThat(fixedSvg)
        .contains(
            "1. 620x620mm Wall Opening",
            "620mm (+20mm)",
            "10mm gap/side",
            "2. Pre-Hung uPVC Window Install",
            "Drip flashing",
            "Packers + screws",
            "uPVC frame + DGU",
            "Low-exp foam",
            "uPVC cill + silicone",
            "De-glaze, pack screws, keep drains clear")
        .doesNotContain("15 deg drip sill", "Inner/outer beads");

    ShedParameters upvcOpening = buildParams(2.4, "Single Door", true, "uPVC Opening");
    String openingSvg =
        OpeningsDiagramBuilder.buildWindowFrameSvg(
            upvcOpening, ShedPlanCalculator.calculate(upvcOpening));
    assertValidSvg(openingSvg);
    assertThat(openingSvg)
        .contains(
            "2. Pre-Hung uPVC Window Install",
            "Opening sash + DGU",
            "De-glaze, pack screws, toe-and-heel sash")
        .doesNotContain("15 deg drip sill", "Inner/outer beads");

    ShedParameters timber = buildParams(2.4, "Single Door", true, "Fixed");
    assertThat(OpeningsDiagramBuilder.doorDiagramTitle(timber))
        .isEqualTo("Door Opening & Ledged Door Construction");
    assertThat(OpeningsDiagramBuilder.windowDiagramTitle(timber))
        .isEqualTo("Window Opening & Timber Frame Detail");
  }

  private ShedParameters buildParams(
      double widthM, String doorType, boolean includeWindows, String windowType) {
    return new ShedParameters(
        widthM,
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
        includeWindows,
        "Width",
        includeWindows ? "Both Sides" : "",
        doorType,
        new ShedOpeningsConfig(
            includeWindows ? 2 : 0, ShedWindowType.parse(windowType), false, java.util.List.of()),
        ShedInsulationSpec.NONE,
        ShedFinishSpec.DEFAULT);
  }

  private void assertValidSvg(String svg) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>");
    assertThat(svg.length()).isLessThan(32_000);
  }
}
