package com.shedplanner.planner.service;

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
    assertValidSvg(foundScrews, "<circle cx='54' cy='36' r='4'");
    assertThat(foundScrews)
        .contains(
            "cx='226' cy='94'",
            "W: 3.0m (9ft 10in)",
            "L: 4.5m (14ft 9in)",
            "2 rows x 4 (max 1.5m / 4ft 11in)",
            "3.0m x 4.5m (Ground Screws)",
            "Imperial: 9ft 10in x 14ft 9in");

    String floorSvg = ShedDiagramBuilder.buildFloorFramingSvg(screwsApex, screwsCalc);
    assertValidSvg(floorSvg, "47x150mm (2x6) @ 400mm (16in)");
    assertThat(floorSvg)
        .contains(
            "<line x1='63' y1='28' x2='63' y2='102'",
            "L: 4.5m (14ft 9in)",
            "W: 3.0m (9ft 10in)",
            "Joists @ 400mm (16in) centres",
            "5x 18mm (3/4in) OSB");

    String wallSvg = ShedDiagramBuilder.buildWallFramingSvg(screwsApex, screwsCalc);
    assertValidSvg(wallSvg, "Front: 3.0m (9ft 10in) x 2.3m (7ft 7in) H");
    assertThat(wallSvg)
        .contains(
            "<line x1='69' y1='28' x2='69' y2='102'",
            "47x100mm (2x4) @ 400mm (16in) | 9 studs | Door",
            "Studs @ 400mm (16in) centres",
            "0.85x1.9m",
            "2ft 9in x 6ft 3in",
            "DOOR");

    String roofSvg = ShedDiagramBuilder.buildRoofProfileSvg(screwsApex, screwsCalc);
    assertValidSvg(roofSvg, "Apex Roof | 47x75mm (2x3)");
    assertThat(roofSvg)
        .contains(
            "300mm (1ft) overhang | Pitch 22.5 deg",
            "Eaves: 2.3m (7ft 7in)",
            "Peak: 2.9m (9ft 7in)",
            "Span: 1.6m (5ft 4in)",
            "8x 18mm (3/4in) OSB | Span 1.6m (5ft 4in)");

    String cladSvg = ShedDiagramBuilder.buildCladdingSectionSvg(screwsApex, screwsCalc);
    assertValidSvg(cladSvg, "Cladding: 39 m2 (420 sq ft)");
    assertThat(cladSvg)
        .contains(
            "Wall ~131mm (5in)",
            "H: 2.3m (7ft 7in)",
            "Keep cladding &gt;=150mm (6in) above soil",
            "Stud: 47x100mm (2x4)",
            "9mm (3/8in) OSB3 Sheathing",
            "Membrane: 2 rolls");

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
    assertValidSvg(foundPillars, "<rect x='50' y='32' width='8' height='8'");
    assertThat(foundPillars).contains("x='222' y='90'");
    assertValidSvg(
        ShedDiagramBuilder.buildFloorFramingSvg(pillarsPent, pillarsCalc),
        "47x100mm (2x4) @ 600mm (24in)");
    assertThat(ShedDiagramBuilder.buildFloorFramingSvg(pillarsPent, pillarsCalc))
        .contains("6x 22mm (7/8in) boards");
    assertValidSvg(
        ShedDiagramBuilder.buildRoofProfileSvg(pillarsPent, pillarsCalc),
        "Pent Roof | 47x150mm (2x6)");
    assertThat(ShedDiagramBuilder.buildRoofProfileSvg(pillarsPent, pillarsCalc))
        .contains(
            "polygon points='64,46 216,68 216,102 64,102'",
            "polygon points='48,36 232,62 232,70 48,44'",
            "Span 2.4m (7ft 10in)");
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(pillarsPent, pillarsCalc))
        .contains(
            "polygon points='46,28 234,40 234,102 46,102'",
            "Front: 2.4m (7ft 10in) | 2.5m-2.1m (8ft 3in-6ft 11in)",
            "transform='rotate(-90 257");
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(pillarsPent, pillarsCalc, WallFace.BACK))
        .contains(
            "polygon points='46,40 234,28 234,102 46,102'",
            "Back: 2.4m (7ft 10in) | 2.1m-2.5m (6ft 11in-8ft 3in)");
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(pillarsPent, pillarsCalc, WallFace.LEFT_SIDE))
        .contains("Left Side: 3.0m (9ft 10in) x 2.5m (8ft 3in) H", "Solid");
    assertThat(
            ShedDiagramBuilder.buildWallFramingSvg(pillarsPent, pillarsCalc, WallFace.RIGHT_SIDE))
        .contains("Right Side: 3.0m (9ft 10in) x 2.1m (6ft 11in) H", "Solid");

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
        ShedDiagramBuilder.buildFoundationSvg(concreteBarn, barnCalc),
        "+100mm (4in) working margin");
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
    assertThat(ShedDiagramBuilder.buildRoofProfileSvg(leanTo, leanCalc))
        .contains(
            "<line x1='64' y1='32' x2='64' y2='104'",
            "polygon points='64,46 216,68 216,102 64,102'",
            "polygon points='64,38 232,62 232,70 64,46'");

    ShedParameters flatLeftWin =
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
            "Deeper Timber Joists",
            "Width",
            "Front Left",
            true,
            "Width",
            "");
    ShedCalculationResult flatCalc = ShedPlanCalculator.calculate(flatLeftWin);
    assertValidSvg(
        ShedDiagramBuilder.buildRoofProfileSvg(flatLeftWin, flatCalc), "Flat Roof (3.6 deg)");
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(flatLeftWin, flatCalc))
        .contains("x='60' y='46'", "x='174' y='52'", "0.6x0.6m", "2ft x 2ft", "Door &amp; 1 Win");

    ShedParameters flatRightWin =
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
            "Deeper Timber Joists",
            "Length",
            "Front Right",
            true,
            "Length",
            "Front & Left Side");
    ShedCalculationResult frCalc = ShedPlanCalculator.calculate(flatRightWin);
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(flatRightWin, frCalc, WallFace.FRONT))
        .contains(
            "x='178' y='46'",
            "x='64' y='52'",
            "Front: 3.0m (9ft 10in) | 2.4m-2.2m (7ft 9in-7ft 3in)",
            "Door &amp; 1 Win");
    assertThat(ShedDiagramBuilder.buildWallFramingSvg(flatRightWin, frCalc, WallFace.LEFT_SIDE))
        .contains("Left Side: 2.4m (7ft 10in) x 2.4m (7ft 9in) H", "1 Win", "x='122' y='52'");

    ShedParameters quickJack =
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
    ShedCalculationResult qjCalc = ShedPlanCalculator.calculate(quickJack);
    String qjFoundationSvg = ShedDiagramBuilder.buildFoundationSvg(quickJack, qjCalc);
    assertValidSvg(qjFoundationSvg, "QuickJack: 12x 200mm/8in");
    assertThat(qjFoundationSvg)
        .contains(
            "3x4 grid | 200mm (8in) plates",
            "r='5.5' fill='#d97706'",
            "Imperial: 9ft 10in x 14ft 9in");

    ShedParameters doubleDoorFront =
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
            "Double");
    assertValidSvg(
        ShedDiagramBuilder.buildWallFramingSvg(
            doubleDoorFront, ShedPlanCalculator.calculate(doubleDoorFront), WallFace.FRONT),
        "DOUBLE DOOR");
    assertThat(
            ShedDiagramBuilder.buildWallFramingSvg(
                doubleDoorFront, ShedPlanCalculator.calculate(doubleDoorFront), WallFace.FRONT))
        .contains("1.5x1.9m", "4ft 11in x 6ft 3in", "Double Door");

    ShedParameters upvcSingleFront =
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
            "uPVC Single Door",
            new ShedOpeningsConfig(1, ShedWindowType.UPVC_FIXED, false, java.util.List.of()),
            ShedInsulationSpec.NONE,
            ShedFinishSpec.DEFAULT);
    assertThat(
            ShedDiagramBuilder.buildWallFramingSvg(
                upvcSingleFront, ShedPlanCalculator.calculate(upvcSingleFront), WallFace.FRONT))
        .contains("uPVC DOOR", "0.92x1.95m", "0.62x0.62m", "uPVC (+20mm)");

    ShedParameters upvcBiFoldFront =
        new ShedParameters(
            4.0,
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
            "uPVC Bi-Fold Doors (3.0m Wide Full Opening)");
    assertThat(
            ShedDiagramBuilder.buildWallFramingSvg(
                upvcBiFoldFront, ShedPlanCalculator.calculate(upvcBiFoldFront), WallFace.FRONT))
        .contains("uPVC BI-FOLD", "3.02x1.95m");
  }

  private void assertValidSvg(String svg, String expectedToken) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>").contains(expectedToken);
    assertThat(svg.length()).isLessThan(32_000);
  }
}
