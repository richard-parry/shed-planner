package com.shedplanner.service.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.shedplanner.service.domain.ProjectParameter;
import com.shedplanner.service.domain.ShedProject;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class ShedPlanCalculatorTest {

  @Test
  void calculatesGroundScrewsWithDeeperTimberVsMoreSupportsOptions() {
    ShedParameters deeperParams =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "Ground Screws",
            "Apex Roof",
            "Feather Board",
            "EPDM",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult deeper = ShedPlanCalculator.calculate(deeperParams);

    assertThat(deeper.floorAreaM2()).isCloseTo(13.5, within(1e-4));
    assertThat(deeper.activeBearerRows()).isEqualTo(2);
    assertThat(deeper.supportsPerBearer()).isEqualTo(4);
    assertThat(deeper.activeGroundSupports()).isEqualTo(8);
    assertThat(deeper.bearerLinearMeters()).isEqualTo(10);
    assertThat(deeper.floorJoistCount()).isEqualTo(13);
    assertThat(deeper.floorJoistLinearMeters())
        .isEqualTo(deeper.floorTimberPlan().totalPurchasedLinearMeters())
        .isEqualTo(59);
    assertThat(deeper.joistHangerCount()).isEqualTo(26);
    assertThat(deeper.selectedFloorOption().section().imperialLabel()).isEqualTo("2x6");
    assertThat(deeper.selectedFloorOption().clearSpanM()).isCloseTo(3.0, within(1e-4));
    assertThat(deeper.deeperTimberOption().totalSupports()).isEqualTo(8);
    assertThat(deeper.moreSupportsOption().totalSupports()).isEqualTo(12);
    assertThat(deeper.moreSupportsOption().section().imperialLabel()).isEqualTo("2x4");
    assertThat(deeper.wallStudSection().imperialLabel()).isEqualTo("2x4");
    assertThat(deeper.wallStudCount()).isEqualTo(46);
    assertThat(deeper.wallTimberLinearMeters())
        .isEqualTo(deeper.wallTimberPlan().totalPurchasedLinearMeters())
        .isGreaterThan(140);
    assertThat(deeper.netWallAreaM2()).isCloseTo(34.749, within(1e-2));
    assertThat(deeper.osb9WallSheets()).isEqualTo(13);
    assertThat(deeper.claddingAreaM2()).isEqualTo(40);
    assertThat(deeper.breatherMembraneRolls()).isEqualTo(2);
    assertThat(deeper.claddingNailPacks()).isEqualTo(2);
    assertThat(deeper.roofPitchDegrees()).isCloseTo(22.5, within(1e-4));
    assertThat(deeper.roofRiseM()).isCloseTo(0.6213, within(1e-3));
    assertThat(deeper.roofClearSpanM()).isCloseTo(1.6236, within(1e-3));
    assertThat(deeper.roofLengthM()).isCloseTo(5.1, within(1e-4));
    assertThat(deeper.roofAreaM2()).isCloseTo(19.873, within(1e-2));
    assertThat(deeper.rafterSection().imperialLabel()).isEqualTo("2x3");
    assertThat(deeper.rafterMemberCount()).isEqualTo(28);
    assertThat(deeper.roofTimberLinearMeters())
        .isEqualTo(deeper.roofTimberPlan().totalPurchasedLinearMeters())
        .isGreaterThan(70);
    assertThat(deeper.requiresIntermediatePurlin()).isFalse();
    assertThat(deeper.osb18RoofSheets()).isEqualTo(8);
    assertThat(deeper.roofCoveringKey()).isEqualTo("roofing_epdm");
    assertThat(deeper.roofCoveringQuantity()).isEqualTo(23);
    assertThat(deeper.structuralScrewBoxes()).isEqualTo(3);

    ShedParameters moreSupportsParams =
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
            "More Ground Supports");
    ShedCalculationResult moreSupports = ShedPlanCalculator.calculate(moreSupportsParams);

    assertThat(moreSupports.activeBearerRows()).isEqualTo(3);
    assertThat(moreSupports.activeGroundSupports()).isEqualTo(12);
    assertThat(moreSupports.bearerLinearMeters()).isEqualTo(15);
    assertThat(moreSupports.selectedFloorOption().section().imperialLabel()).isEqualTo("2x4");
    assertThat(moreSupports.selectedFloorOption().clearSpanM()).isCloseTo(1.5, within(1e-4));
    assertThat(moreSupports.osb18FloorSheets()).isEqualTo(5);
    assertThat(moreSupports.flooring22Boards()).isEqualTo(11);
  }

  @Test
  void solidBaseHasZeroGroundSupportsAndSupportsAllRoofAndCoveringTypes() {
    ShedParameters pentMetal =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Poured Concrete",
            "Pent Roof",
            "Metal",
            "Metal",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult pentCalc = ShedPlanCalculator.calculate(pentMetal);
    assertThat(pentCalc.activeGroundSupports()).isZero();
    assertThat(pentCalc.activeBearerRows()).isZero();
    assertThat(pentCalc.bearerLinearMeters()).isZero();
    assertThat(pentCalc.roofCoveringKey()).isEqualTo("roofing_metal");
    assertThat(pentCalc.wallStudSection().imperialLabel()).isEqualTo("2x3");
    assertThat(pentCalc.rafterSection().imperialLabel()).isEqualTo("2x5");
    assertThat(pentCalc.rafterMemberCount()).isEqualTo(10);
    assertThat(pentCalc.roofRiseM()).isCloseTo(0.4232, within(1e-3));
    assertThat(pentCalc.roofLengthM()).isCloseTo(3.6, within(1e-4));
    assertThat(pentCalc.roofAreaM2()).isCloseTo(10.967, within(1e-2));
    assertThat(pentCalc.roofTimberLinearMeters())
        .isEqualTo(pentCalc.roofTimberPlan().totalPurchasedLinearMeters())
        .isGreaterThan(30);
    assertThat(pentCalc.osb18RoofSheets()).isEqualTo(5);
    assertThat(pentCalc.roofCoveringQuantity()).isEqualTo(13);
    assertThat(pentCalc.wallHeightSpec().monoPitch()).isTrue();
    assertThat(pentCalc.wallHeightSpec().highWallHeightMm()).isEqualTo(2623);

    ShedParameters barnShingles =
        new ShedParameters(
            3.6,
            4.8,
            2.4,
            "Paving Slabs",
            "Barn (Gambrel)",
            "Log",
            "Felt Shingles",
            600,
            "22mm Flooring Boards",
            "Deeper Timber Joists");
    ShedCalculationResult barnCalc = ShedPlanCalculator.calculate(barnShingles);
    assertThat(barnCalc.activeGroundSupports()).isZero();
    assertThat(barnCalc.roofCoveringKey()).isEqualTo("roofing_felt_shingles");
    assertThat(barnCalc.wallStudSection().imperialLabel()).isEqualTo("2x4");
    assertThat(barnCalc.rafterMemberCount()).isEqualTo(20);
    assertThat(barnCalc.roofRiseM()).isCloseTo(1.2708, within(1e-3));
    assertThat(barnCalc.roofClearSpanM()).isCloseTo(1.4366, within(1e-3));
    assertThat(barnCalc.roofLengthM()).isCloseTo(5.4, within(1e-4));
    assertThat(barnCalc.roofAreaM2()).isCloseTo(28.57, within(0.1));
    assertThat(barnCalc.roofTimberLinearMeters())
        .isEqualTo(barnCalc.roofTimberPlan().totalPurchasedLinearMeters())
        .isGreaterThan(70);
    assertThat(barnCalc.osb18RoofSheets()).isEqualTo(11);
    assertThat(barnCalc.roofCoveringQuantity()).isEqualTo(11);
    assertThat(barnCalc.netWallAreaM2()).isCloseTo(44.942, within(1e-2));
    assertThat(barnCalc.osb9WallSheets()).isEqualTo(17);
    assertThat(barnCalc.claddingAreaM2()).isEqualTo(50);

    ShedParameters leanToLiquid =
        new ShedParameters(
            5.5,
            3.0,
            2.2,
            "Gravel Base",
            "Lean-To",
            "Tongue and Groove",
            "Liquid Roof",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult leanCalc = ShedPlanCalculator.calculate(leanToLiquid);
    assertThat(leanCalc.requiresIntermediatePurlin()).isTrue();
    assertThat(leanCalc.roofCoveringKey()).isEqualTo("roofing_liquid");
    assertThat(leanCalc.roofAreaM2()).isCloseTo(22.29, within(0.1));
    assertThat(leanCalc.osb18RoofSheets()).isEqualTo(9);
    assertThat(leanCalc.roofCoveringQuantity()).isEqualTo(5);

    ShedParameters feltDefault =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Plastic Grids",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "Deeper Timber Joists");
    ShedCalculationResult feltCalc = ShedPlanCalculator.calculate(feltDefault);
    assertThat(feltCalc.roofCoveringKey()).isEqualTo("roofing_felt");
    assertThat(feltCalc.roofCoveringQuantity()).isEqualTo(2);
  }

  @Test
  void parsesProjectParametersWithDefaultsAndBounds() {
    Instant now = Instant.now();
    ShedProject project = new ShedProject("u1", "Shed", "Test", now, now);
    project.addParameter(new ProjectParameter("width", "not-a-number", "m"));
    project.addParameter(new ProjectParameter("length", "-2", "m"));
    project.addParameter(new ProjectParameter("height", "9.0", "m"));
    project.addParameter(new ProjectParameter("stud_spacing", "0.6", "m"));
    project.addParameter(new ProjectParameter("base_material", "Elevated Timber Frame", ""));
    project.addParameter(new ProjectParameter("floor_decking", "22mm Flooring Boards", ""));
    project.addParameter(
        new ProjectParameter("floor_support_strategy", "More Ground Supports", ""));

    ShedParameters parsed = ShedParameters.fromProject(project);
    assertThat(parsed.widthMeters()).isEqualTo(ShedParameters.DEFAULT_WIDTH_M);
    assertThat(parsed.lengthMeters()).isEqualTo(ShedParameters.DEFAULT_LENGTH_M);
    assertThat(parsed.heightMeters()).isEqualTo(4.0);
    assertThat(parsed.studSpacingMm()).isEqualTo(600);
    assertThat(parsed.isSolidBase()).isFalse();
    assertThat(parsed.usesGroundScrews()).isFalse();
    assertThat(parsed.usesFlooringBoards22mm()).isTrue();
    assertThat(parsed.prefersMoreGroundSupports()).isTrue();
  }
}
