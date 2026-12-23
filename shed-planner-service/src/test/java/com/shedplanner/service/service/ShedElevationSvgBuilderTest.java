package com.shedplanner.service.service;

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
    assertValid(frontApex, "Front View: 3.0m W x 2.9m H (Apex Roof)", "<circle cx='61' cy='120'");
    assertThat(frontApex)
        .contains(
            "#2d3748",
            "#d6ab7c",
            "<circle cx='199' cy='120'",
            "<line x1='55' y1='67' x2='205' y2='67'");
    assertValid(sideApex, "Side View: 4.5m L x 2.3m Eaves (Tongue &amp; Groove)", "<circle");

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
            "polygon points='55,36 205,58 205,112 55,112'",
            "polygon points='43,28 217,54 217,60 43,34'",
            "<line x1='70' y1='38' x2='70' y2='112'");
    assertValid(sidePent, "Metal", "rect x='43' y='34' width='174' height='24'");
    assertThat(sidePent).contains("<line x1='70' y1='58' x2='70' y2='112'");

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
            "polygon points='55,58 205,36 205,112 55,112'",
            "polygon points='43,54 217,28 217,34 43,60'",
            "<line x1='178' y1='40' x2='205' y2='40'");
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
        .contains("<line x1='70' y1='56' x2='70' y2='112'");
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
        .contains("<line x1='55' y1='40' x2='82' y2='40'");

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
  }

  private void assertValid(String svg, String tokenA, String tokenB) {
    assertThat(svg).startsWith("<svg").endsWith("</svg>").contains(tokenA, tokenB);
    assertThat(svg.length()).isLessThan(4000);
  }
}
