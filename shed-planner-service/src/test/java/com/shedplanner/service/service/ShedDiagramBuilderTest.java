package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShedDiagramBuilderTest {

  @Test
  void generatesCompactSvgDiagramsForAllRoofAndBaseTypes() {
    ShedParameters screwsApex =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "Ground Screws",
            "Apex Roof",
            "Tongue & Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult screwsCalc = ShedPlanCalculator.calculate(screwsApex);

    String foundScrews = ShedDiagramBuilder.buildFoundationSvg(screwsApex, screwsCalc);
    assertValidSvg(foundScrews, "<circle cx='38' cy='26' r='4'");
    assertThat(foundScrews).contains("cx='222' cy='84'", "3.0m x 4.5m (Ground Screws)");

    String floorSvg = ShedDiagramBuilder.buildFloorFramingSvg(screwsApex, screwsCalc);
    assertValidSvg(floorSvg, "2x6 @ 400mm | 5x 18mm OSB");
    assertThat(floorSvg).contains("<line x1='48' y1='18' x2='48' y2='92'");

    String wallSvg = ShedDiagramBuilder.buildWallFramingSvg(screwsApex, screwsCalc);
    assertValidSvg(wallSvg, "2x4 @ 400mm | 13x 9mm OSB");
    assertThat(wallSvg).contains("<line x1='48' y1='18' x2='48' y2='92'");

    assertValidSvg(
        ShedDiagramBuilder.buildRoofProfileSvg(screwsApex, screwsCalc),
        "Apex Roof | 2x3 | 7x 18mm OSB");
    assertValidSvg(
        ShedDiagramBuilder.buildCladdingSectionSvg(screwsApex, screwsCalc),
        "Cladding: 39 m2 | Membrane: 2 rolls");

    ShedParameters pillarsPent =
        new ShedParameters(
            2.4,
            3.0,
            2.1,
            "Elevated Timber Frame",
            "Pent Roof",
            "Feather Board",
            "Felt",
            600,
            "22mm Flooring Boards",
            "More Ground Supports");
    ShedCalculationResult pillarsCalc = ShedPlanCalculator.calculate(pillarsPent);
    String foundPillars = ShedDiagramBuilder.buildFoundationSvg(pillarsPent, pillarsCalc);
    assertValidSvg(foundPillars, "<rect x='34' y='22' width='8' height='8'");
    assertThat(foundPillars).contains("x='218' y='80'");
    assertValidSvg(
        ShedDiagramBuilder.buildFloorFramingSvg(pillarsPent, pillarsCalc),
        "2x4 @ 600mm | 6x 22mm boards");
    assertValidSvg(
        ShedDiagramBuilder.buildRoofProfileSvg(pillarsPent, pillarsCalc),
        "Pent Roof | 2x6 | 4x 18mm OSB");

    ShedParameters concreteBarn =
        new ShedParameters(
            3.0,
            4.0,
            2.2,
            "Poured Concrete",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult barnCalc = ShedPlanCalculator.calculate(concreteBarn);
    assertValidSvg(
        ShedDiagramBuilder.buildFoundationSvg(concreteBarn, barnCalc), "Poured Concrete");
    assertValidSvg(
        ShedDiagramBuilder.buildRoofProfileSvg(concreteBarn, barnCalc), "Barn (Gambrel)");

    ShedParameters leanTo =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Lean-To",
            "Metal",
            "Metal",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult leanCalc = ShedPlanCalculator.calculate(leanTo);
    assertValidSvg(ShedDiagramBuilder.buildRoofProfileSvg(leanTo, leanCalc), "Lean-To");
  }

  private void assertValidSvg(String svg, String expectedToken) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>").contains(expectedToken);
    assertThat(svg.length()).isLessThan(4000);
  }
}
