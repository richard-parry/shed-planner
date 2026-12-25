package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.StructuralCheckDto;
import java.util.List;
import org.junit.jupiter.api.Test;

class StructuralScreeningEvaluatorTest {

  @Test
  void evaluatesSolidBaseApexShedWithAllChecksPassing() {
    ShedParameters params =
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
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);

    List<StructuralCheckDto> checks = StructuralScreeningEvaluator.evaluate(params, calc);

    assertThat(checks)
        .extracting(StructuralCheckDto::member)
        .containsExactly("Floor Joists", "Wall Studs", "Roof Rafters", "Door Header / Lintel");
    StructuralCheckDto floor = find(checks, "Floor Joists");
    assertThat(floor.spanMeters()).isEqualTo(0.0);
    assertThat(floor.utilizationPercent()).isEqualTo(0);
    assertThat(floor.status()).isEqualTo("PASS");
    assertThat(floor.notes()).contains("Continuously supported");
  }

  @Test
  void flagsAdvisoryForDoubleDoorOn2x3StudsAndOverSpanFlatRoofAndBearers() {
    ShedParameters params =
        new ShedParameters(
            5.5,
            4.5,
            2.4,
            "Ground Screws",
            "Flat Roof",
            "Log",
            "EPDM",
            600,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Width",
            "",
            "Double");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);

    List<StructuralCheckDto> checks = StructuralScreeningEvaluator.evaluate(params, calc);

    assertThat(checks)
        .extracting(StructuralCheckDto::member)
        .contains(
            "Floor Joists",
            "Wall Studs",
            "Flat Roof Joists",
            "Door Header / Lintel",
            "Bearer Beams");

    StructuralCheckDto roof = find(checks, "Flat Roof Joists");
    assertThat(roof.status()).isEqualTo("ADVISORY");
    assertThat(roof.notes()).contains("intermediate purlin");

    StructuralCheckDto bearers = find(checks, "Bearer Beams");
    assertThat(bearers.spanMeters()).isLessThanOrEqualTo(1.5);
    assertThat(bearers.status()).isEqualTo("ADVISORY");
  }

  @Test
  void flagsAdvisoryWhenDoubleDoorUses2x3Studs() {
    ShedParameters params =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "Elevated Timber Frame",
            "Pent Roof",
            "Tongue and Groove",
            "Felt",
            600,
            "18mm OSB",
            "Deeper Timber Joists",
            "Width",
            "Front Center",
            false,
            "Width",
            "",
            "Double");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);

    List<StructuralCheckDto> checks = StructuralScreeningEvaluator.evaluate(params, calc);

    assertThat(find(checks, "Mono-Pitch Rafters")).isNotNull();
    StructuralCheckDto header = find(checks, "Door Header / Lintel");
    assertThat(header.spanMeters()).isEqualTo(1.5);
    assertThat(header.status()).isEqualTo("ADVISORY");
    assertThat(header.notes()).contains("47x100mm (2x4)");

    StructuralCheckDto walls = find(checks, "Wall Studs");
    assertThat(walls.status()).isEqualTo("ADVISORY");
    assertThat(walls.notes()).contains("tall mono-pitch wall");
  }

  @Test
  void evaluatesQuickJackBasePlatesIncludingCapacityWarning() {
    ShedParameters okQuickJack =
        new ShedParameters(
            2.4,
            3.0,
            2.2,
            "QuickJack Pro (Soft Surfaces)",
            "Apex Roof",
            "Tongue and Groove",
            "Felt",
            400,
            "18mm OSB",
            "More Ground Supports");
    List<StructuralCheckDto> okChecks =
        StructuralScreeningEvaluator.evaluate(
            okQuickJack, ShedPlanCalculator.calculate(okQuickJack));
    StructuralCheckDto qjOk = find(okChecks, "QuickJack Base Plates");
    assertThat(qjOk.notes()).contains("kg/jack vs");
    assertThat(qjOk.sectionSize()).contains("Base Plate");

    // Near/over capacity scenario via direct QuickJackSpec construction
    ShedParameters largeParams =
        new ShedParameters(
            3.0,
            4.5,
            2.3,
            "QuickJack Pro (Soft Surfaces)",
            "Apex Roof",
            "Log",
            "Felt Shingles",
            400,
            "22mm Flooring Boards",
            "Deeper Timber Joists");
    ShedCalculationResult baseCalc = ShedPlanCalculator.calculate(largeParams);
    ShedCalculationResult overloadedCalc =
        new ShedCalculationResult(
            baseCalc.floorAreaM2(),
            baseCalc.supportsPerBearer(),
            baseCalc.deeperTimberOption(),
            baseCalc.moreSupportsOption(),
            baseCalc.selectedFloorOption(),
            baseCalc.activeGroundSupports(),
            baseCalc.activeBearerRows(),
            baseCalc.bearerLinearMeters(),
            baseCalc.floorJoistCount(),
            baseCalc.floorJoistLinearMeters(),
            baseCalc.joistHangerCount(),
            baseCalc.osb18FloorSheets(),
            baseCalc.flooring22Boards(),
            baseCalc.wallStudSection(),
            baseCalc.wallStudCount(),
            baseCalc.wallTimberLinearMeters(),
            baseCalc.netWallAreaM2(),
            baseCalc.osb9WallSheets(),
            baseCalc.claddingAreaM2(),
            baseCalc.breatherMembraneRolls(),
            baseCalc.claddingNailPacks(),
            baseCalc.roofPitchDegrees(),
            baseCalc.roofRiseM(),
            baseCalc.roofClearSpanM(),
            baseCalc.roofAreaM2(),
            baseCalc.rafterSection(),
            baseCalc.rafterMemberCount(),
            baseCalc.roofTimberLinearMeters(),
            baseCalc.requiresIntermediatePurlin(),
            baseCalc.osb18RoofSheets(),
            baseCalc.roofCoveringKey(),
            baseCalc.roofCoveringQuantity(),
            baseCalc.structuralScrewBoxes(),
            baseCalc.roofLengthM(),
            baseCalc.rafterCutLengthM(),
            baseCalc.secondaryRafterLengthM(),
            baseCalc.wallHeightSpec(),
            baseCalc.birdsmouthSpec(),
            baseCalc.bearerTimberPlan(),
            baseCalc.floorTimberPlan(),
            baseCalc.wallTimberPlan(),
            baseCalc.roofTimberPlan(),
            baseCalc.floorDeckPlan(),
            baseCalc.wallSheathingPlan(),
            baseCalc.roofSheathingPlan(),
            baseCalc.windowCount(),
            new ShedCalculationResult.QuickJackSpec(
                6,
                2,
                3,
                4,
                2,
                0,
                6600.0,
                1100.0,
                "quickjack_plate_12in",
                "12\" (300mm) Base Plate",
                12,
                300,
                1000,
                true));
    List<StructuralCheckDto> overloadedChecks =
        StructuralScreeningEvaluator.evaluate(largeParams, overloadedCalc);
    StructuralCheckDto qjOver = find(overloadedChecks, "QuickJack Base Plates");
    assertThat(qjOver.status()).isEqualTo("ADVISORY");
    assertThat(qjOver.utilizationPercent()).isGreaterThanOrEqualTo(110);
    assertThat(qjOver.notes()).contains("exceeds");
  }

  private static StructuralCheckDto find(List<StructuralCheckDto> checks, String member) {
    return checks.stream()
        .filter(c -> c.member().equals(member))
        .findFirst()
        .orElseThrow(() -> new AssertionError("Missing structural check: " + member));
  }
}
