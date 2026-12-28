package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ShedElevationSvgBuilderTest {

  @Test
  void buildsFrontAndSideViewsAcrossRoofsCladdingsCoveringsAndBases() {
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
    String frontApex = ShedElevationSvgBuilder.buildFrontViewSvg(screwsApex, screwsCalc);
    String sideApex = ShedElevationSvgBuilder.buildSideViewSvg(screwsApex, screwsCalc);
    assertValid(frontApex, "Front View: 3.0m W x 2.9m H (Apex Roof)", "<circle cx='71' cy='120'");
    assertThat(frontApex)
        .contains(
            "(9ft 10in W x 9ft 7in H)",
            "Width: 3.0m (9ft 10in)",
            "Side: 2.3m (7ft 7in)",
            "Height: 2.9m (9ft 7in)",
            "transform='rotate(-90",
            "#2d3748",
            "#d6ab7c",
            "<circle cx='209' cy='120'",
            "<line x1='65' y1='67' x2='215' y2='67'");
    assertValid(sideApex, "Side View: 4.5m L x 2.3m Eaves (Tongue &amp; Groove)", "<circle");
    assertThat(sideApex)
        .contains("(14ft 9in L x 7ft 7in Eaves)", "Depth: 4.5m (14ft 9in)", "Side: 2.3m (7ft 7in)");

    ShedParameters pillarsPent =
        new ShedParameters(
            2.4,
            3.0,
            2.1,
            "Elevated Timber Frame",
            "Pent Roof",
            "Metal",
            "Metal",
            600,
            "22mm Flooring Boards",
            "More Ground Supports");
    ShedCalculationResult pentCalc = ShedPlanCalculator.calculate(pillarsPent);
    String frontPent = ShedElevationSvgBuilder.buildFrontViewSvg(pillarsPent, pentCalc);
    String sidePent = ShedElevationSvgBuilder.buildSideViewSvg(pillarsPent, pentCalc);
    assertValid(frontPent, "Pent Roof", "#a0aec0");
    assertThat(frontPent)
        .contains(
            "#4a5568",
            "width='8' height='6'",
            "polygon points='65,36 215,58 215,112 65,112'",
            "polygon points='53,28 227,54 227,60 53,34'",
            "High: 2.5m (8ft 3in)",
            "Low: 2.1m (6ft 11in)",
            "<line x1='80' y1='38' x2='80' y2='112'");
    assertValid(sidePent, "Metal", "rect x='53' y='34' width='174' height='24'");
    assertThat(sidePent).contains("<line x1='80' y1='58' x2='80' y2='112'");

    ShedParameters concreteBarn =
        new ShedParameters(
            3.6,
            4.8,
            2.4,
            "Poured Concrete",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult barnCalc = ShedPlanCalculator.calculate(concreteBarn);
    String frontBarn = ShedElevationSvgBuilder.buildFrontViewSvg(concreteBarn, barnCalc);
    assertValid(frontBarn, "Barn (Gambrel)", "#b87a4b");
    assertThat(frontBarn).contains("#744210", "fill='#a0aec0'");

    ShedParameters leanLiquid =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Lean-To",
            "Feather Board",
            "Liquid Roof",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult leanCalc = ShedPlanCalculator.calculate(leanLiquid);
    String frontLean = ShedElevationSvgBuilder.buildFrontViewSvg(leanLiquid, leanCalc);
    assertValid(frontLean, "Lean-To", "#c89666");
    assertThat(frontLean)
        .contains(
            "#2c5282",
            "polygon points='65,36 215,58 215,112 65,112'",
            "polygon points='65,30 227,54 227,60 65,36'",
            "<line x1='65' y1='40' x2='92' y2='40'");
    ShedParameters metalLean =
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
    assertThat(
            ShedElevationSvgBuilder.buildFrontViewSvg(
                metalLean, ShedPlanCalculator.calculate(metalLean)))
        .contains("<line x1='80' y1='38' x2='80' y2='112'");
    ShedParameters leanLengthFront =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Lean-To",
            "Feather Board",
            "Liquid Roof",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Length",
            "");
    assertThat(
            ShedElevationSvgBuilder.buildSideViewSvg(
                leanLengthFront, ShedPlanCalculator.calculate(leanLengthFront)))
        .contains(
            "polygon points='65,58 215,36 215,112 65,112'",
            "polygon points='53,54 215,30 215,36 53,60'");
    ShedParameters woodPent =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Paving Slabs",
            "Pent Roof",
            "Log",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    assertThat(
            ShedElevationSvgBuilder.buildFrontViewSvg(
                woodPent, ShedPlanCalculator.calculate(woodPent)))
        .contains("<line x1='65' y1='40' x2='92' y2='40'");

    ShedParameters felt =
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
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(felt, ShedPlanCalculator.calculate(felt)),
        "#3f4a56",
        "Front View:");

    ShedParameters flatWidthLeftWin =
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
    ShedCalculationResult fwCalc = ShedPlanCalculator.calculate(flatWidthLeftWin);
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(flatWidthLeftWin, fwCalc),
        "Flat 3.6 deg",
        "polygon points='53,42 227,50 227,58 53,50'");
    assertThat(ShedElevationSvgBuilder.buildFrontViewSvg(flatWidthLeftWin, fwCalc))
        .contains("rect x='78' y='68'", "rect x='148' y='70'");
    assertValid(
        ShedElevationSvgBuilder.buildSideViewSvg(flatWidthLeftWin, fwCalc),
        "rect x='53' y='44' width='174' height='14'",
        "rect x='120' y='70'");

    ShedParameters flatLengthSideDoorWin =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Flat Roof",
            "Metal",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Length",
            "Left Side",
            true,
            "Width",
            "");
    ShedCalculationResult flCalc = ShedPlanCalculator.calculate(flatLengthSideDoorWin);
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(flatLengthSideDoorWin, flCalc),
        "Flat 2.4 deg",
        "rect x='53' y='44' width='174' height='14'");
    assertThat(ShedElevationSvgBuilder.buildFrontViewSvg(flatLengthSideDoorWin, flCalc))
        .contains("rect x='120' y='70'")
        .doesNotContain("y='68' width='38'");
    assertValid(
        ShedElevationSvgBuilder.buildSideViewSvg(flatLengthSideDoorWin, flCalc),
        "polygon points='53,42 227,50 227,58 53,50'",
        "rect x='84' y='68'");
    assertThat(ShedElevationSvgBuilder.buildSideViewSvg(flatLengthSideDoorWin, flCalc))
        .contains("rect x='146' y='70'");

    ShedParameters frontRightSideDoorNoWin =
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
            "Front Right",
            true,
            "Width",
            "");
    assertThat(
            ShedElevationSvgBuilder.buildFrontViewSvg(
                frontRightSideDoorNoWin, ShedPlanCalculator.calculate(frontRightSideDoorNoWin)))
        .contains("rect x='86' y='70'", "rect x='164' y='68'");

    ShedParameters sideDoorNoWin =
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
            "Right Side",
            false,
            "Width",
            "");
    ShedCalculationResult sdCalc = ShedPlanCalculator.calculate(sideDoorNoWin);
    assertThat(ShedElevationSvgBuilder.buildSideViewSvg(sideDoorNoWin, sdCalc))
        .contains("rect x='121' y='68'")
        .doesNotContain("fill='#cfe8f7'");
    assertThat(ShedElevationSvgBuilder.buildFrontViewSvg(sideDoorNoWin, sdCalc))
        .doesNotContain("fill='#cfe8f7'")
        .doesNotContain("y='68' width='38'");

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
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(
            quickJack, ShedPlanCalculator.calculate(quickJack)),
        "fill='#2c4c3b'",
        "y1='115'");

    ShedParameters longFront =
        new ShedParameters(
            2.4,
            3.6,
            2.2,
            "Paving Slabs",
            "Pent Roof",
            "Tongue and Groove",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            true,
            "Length",
            "Front");
    ShedCalculationResult lfCalc = ShedPlanCalculator.calculate(longFront);
    String lfFront = ShedElevationSvgBuilder.buildFrontViewSvg(longFront, lfCalc);
    String lfSide = ShedElevationSvgBuilder.buildSideViewSvg(longFront, lfCalc);
    assertValid(lfFront, "Front View: 3.6m L", "rect x='53' y='34'");
    assertThat(lfFront)
        .contains("rect x='121' y='68'", "rect x='74' y='70'", "Front: 3.6m (11ft 10in)");
    assertValid(lfSide, "Side View: 2.4m W", "polygon points='65,36 215,58 215,112 65,112'");
    assertThat(lfSide).doesNotContain("fill='#cfe8f7'");

    ShedParameters flatLenFrontLen =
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
            "Left Side",
            true,
            "Length",
            "Left Side");
    ShedCalculationResult flflCalc = ShedPlanCalculator.calculate(flatLenFrontLen);
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(flatLenFrontLen, flflCalc),
        "Front View: 3.6m L",
        "polygon points='65,50 215,58 215,112 65,112'");
    assertValid(
        ShedElevationSvgBuilder.buildSideViewSvg(flatLenFrontLen, flflCalc),
        "Side View: 2.4m W",
        "rect x='84' y='68'");
    assertThat(ShedElevationSvgBuilder.buildSideViewSvg(flatLenFrontLen, flflCalc))
        .contains("rect x='146' y='70'");

    ShedParameters doubleFront =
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
    ShedCalculationResult dfCalc = ShedPlanCalculator.calculate(doubleFront);
    assertValid(
        ShedElevationSvgBuilder.buildFrontViewSvg(doubleFront, dfCalc),
        "rect x='122' y='68' width='60'",
        "rect x='72' y='70'");

    ShedParameters doubleSide =
        new ShedParameters(
            1.83,
            2.44,
            2.2,
            "Paving Slabs",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Left Side",
            true,
            "Width",
            "Left Side",
            "Double");
    ShedCalculationResult dsCalc = ShedPlanCalculator.calculate(doubleSide);
    assertValid(
        ShedElevationSvgBuilder.buildSideViewSvg(doubleSide, dsCalc),
        "rect x='74' y='68' width='60'",
        "rect x='154' y='70'");

    // Stable door + Shed Paint Forest Green + Opening window
    ShedParameters stableGreen =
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
            "Stable Door",
            new ShedOpeningsConfig(1, ShedWindowType.OPENING, false, java.util.List.of()),
            ShedInsulationSpec.NONE,
            new ShedFinishSpec("Shed Paint", "Forest Green"));
    String sgFront =
        ShedElevationSvgBuilder.buildFrontViewSvg(
            stableGreen, ShedPlanCalculator.calculate(stableGreen));
    assertValid(sgFront, "#2f4f3e", "#243b2f");
    assertThat(sgFront).contains("y1='90'", "y2='90'", "stroke='#2b6cb0'");

    // Manual placement with 2 Styrene Panel windows on Front wall
    ShedParameters manualStyrene =
        new ShedParameters(
            3.0,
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
            "Front",
            "Single Door",
            new ShedOpeningsConfig(
                2,
                ShedWindowType.STYRENE_PANEL,
                true,
                java.util.List.of(
                    new ShedOpening(
                        "D1",
                        ShedOpening.OpeningKind.DOOR,
                        WallFace.FRONT,
                        1075,
                        850,
                        1900,
                        0,
                        "Single Door"),
                    new ShedOpening(
                        "W1",
                        ShedOpening.OpeningKind.WINDOW,
                        WallFace.FRONT,
                        250,
                        600,
                        600,
                        1050,
                        "Styrene Panel"),
                    new ShedOpening(
                        "W2",
                        ShedOpening.OpeningKind.WINDOW,
                        WallFace.FRONT,
                        2150,
                        600,
                        600,
                        1050,
                        "Styrene Panel"))),
            ShedInsulationSpec.NONE,
            new ShedFinishSpec("Wood Stain", "Duck Egg"));
    String msFront =
        ShedElevationSvgBuilder.buildFrontViewSvg(
            manualStyrene, ShedPlanCalculator.calculate(manualStyrene));
    assertValid(msFront, "#97aeb0", "#e6f4fb");

    ShedParameters upvcSingleElev =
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
            new ShedOpeningsConfig(1, ShedWindowType.UPVC_OPENING, false, java.util.List.of()),
            ShedInsulationSpec.NONE,
            ShedFinishSpec.DEFAULT);
    String upvcSingleFront =
        ShedElevationSvgBuilder.buildFrontViewSvg(
            upvcSingleElev, ShedPlanCalculator.calculate(upvcSingleElev));
    assertThat(upvcSingleFront)
        .startsWith("<svg")
        .endsWith("</svg>")
        .contains("fill='#f7fafc'", "fill='#cfe8f7'")
        .doesNotContain("#5a3a1e");

    ShedParameters upvcFrenchElev =
        new ShedParameters(
            3.0,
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
            "uPVC Double French Doors");
    String upvcFrenchFront =
        ShedElevationSvgBuilder.buildFrontViewSvg(
            upvcFrenchElev, ShedPlanCalculator.calculate(upvcFrenchElev));
    assertThat(upvcFrenchFront)
        .startsWith("<svg")
        .endsWith("</svg>")
        .contains("fill='#f7fafc'", "opacity='0.8'")
        .doesNotContain("#5a3a1e");
  }

  private void assertValid(String svg, String tokenA, String tokenB) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>").contains(tokenA, tokenB);
    assertThat(svg.length()).isLessThan(32_000);
  }
}
