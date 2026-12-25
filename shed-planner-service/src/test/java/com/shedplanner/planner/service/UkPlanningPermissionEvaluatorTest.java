package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.dto.PlanningRuleCheckDto;
import com.shedplanner.planner.dto.UkPlanningAssessmentDto;
import org.junit.jupiter.api.Test;

class UkPlanningPermissionEvaluatorTest {

  private static ShedParameters params(double width, double length, double height, String roof) {
    return new ShedParameters(
        width,
        length,
        height,
        "Paving Slabs",
        roof,
        "Tongue and Groove",
        "Felt",
        400,
        "18mm OSB",
        "Deeper Timber Joists");
  }

  private static PlanningRuleCheckDto findCheck(UkPlanningAssessmentDto dto, String name) {
    return dto.checks().stream().filter(c -> c.ruleName().equals(name)).findFirst().orElseThrow();
  }

  @Test
  void returnsNotCheckedWhenDisabled() {
    ShedParameters p = params(2.4, 3.0, 2.2, "Apex Roof");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(p);
    UkPlanningInputs inputs = new UkPlanningInputs(false, false, "none", null, false, false, false);

    UkPlanningAssessmentDto result = UkPlanningPermissionEvaluator.evaluate(p, calc, inputs);
    assertThat(result.enabled()).isFalse();
    assertThat(result.status()).isEqualTo("NOT_CHECKED");
    assertThat(result.headline()).isEqualTo("UK Planning Permission Check Not Enabled");
    assertThat(result.eavesHeightMeters()).isEqualTo(2.2);
    assertThat(result.floorAreaM2()).isEqualTo(7.2);
    assertThat(result.overallHeightMeters()).isGreaterThan(2.2);
    assertThat(result.checks()).isEmpty();
    assertThat(result.advisoryNotes()).isEmpty();
  }

  @Test
  void passesAllRulesForCompliantApexShedOver2mFromBoundary() {
    ShedParameters p = params(2.4, 3.0, 2.2, "Apex Roof");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(p);
    UkPlanningInputs inputs = new UkPlanningInputs(true, false, "none", 100.0, false, false, false);

    UkPlanningAssessmentDto result = UkPlanningPermissionEvaluator.evaluate(p, calc, inputs);
    assertThat(result.enabled()).isTrue();
    assertThat(result.status()).isEqualTo("LIKELY_PERMITTED_DEVELOPMENT");
    assertThat(result.headline())
        .isEqualTo("Likely Permitted Development (No Planning Permission Needed)");
    assertThat(result.checks()).hasSize(7);
    assertThat(result.checks()).allMatch(c -> "PASS".equals(c.status()));
    assertThat(result.advisoryNotes()).hasSize(3);
  }

  @Test
  void failsHeightWithin2mOfBoundaryAndPassesPentAtExact250m() {
    ShedParameters apex = params(2.4, 3.0, 2.2, "Apex Roof");
    ShedCalculationResult apexCalc = ShedPlanCalculator.calculate(apex);
    UkPlanningInputs nearBoundary =
        new UkPlanningInputs(true, true, "none", 100.0, false, false, false);

    UkPlanningAssessmentDto apexResult =
        UkPlanningPermissionEvaluator.evaluate(apex, apexCalc, nearBoundary);
    assertThat(apexResult.status()).isEqualTo("PLANNING_PERMISSION_LIKELY_REQUIRED");
    PlanningRuleCheckDto heightCheck = findCheck(apexResult, "Overall Height Limit");
    assertThat(heightCheck.status()).isEqualTo("FAIL");
    assertThat(heightCheck.requirement()).contains("2.50m");
    assertThat(heightCheck.assessment()).contains("more than 2m");

    ShedParameters lowPent = params(2.0, 3.0, 2.0, "Pent Roof");
    ShedCalculationResult pentCalc = ShedPlanCalculator.calculate(lowPent);
    UkPlanningAssessmentDto pentResult =
        UkPlanningPermissionEvaluator.evaluate(lowPent, pentCalc, nearBoundary);
    assertThat(findCheck(pentResult, "Overall Height Limit").status()).isEqualTo("PASS");
    assertThat(pentResult.status()).isEqualTo("LIKELY_PERMITTED_DEVELOPMENT");
  }

  @Test
  void checksDualPitch4mAndSinglePitch3mCapsOver2mFromBoundary() {
    ShedParameters tallPent = params(4.0, 4.0, 2.4, "Pent Roof");
    ShedCalculationResult tallPentCalc = ShedPlanCalculator.calculate(tallPent);
    UkPlanningInputs standard =
        new UkPlanningInputs(true, false, "none", 200.0, false, false, false);
    UkPlanningAssessmentDto tallPentResult =
        UkPlanningPermissionEvaluator.evaluate(tallPent, tallPentCalc, standard);
    // 2.4 + 4.0*tan(10) = 3.11m > 3.00m
    assertThat(findCheck(tallPentResult, "Overall Height Limit").status()).isEqualTo("FAIL");
    assertThat(findCheck(tallPentResult, "Overall Height Limit").requirement()).contains("3.00m");

    ShedParameters tallGambrel = params(5.0, 5.0, 2.5, "Barn (Gambrel)");
    ShedCalculationResult tallGambrelCalc = ShedPlanCalculator.calculate(tallGambrel);
    UkPlanningAssessmentDto tallGambrelResult =
        UkPlanningPermissionEvaluator.evaluate(tallGambrel, tallGambrelCalc, standard);
    assertThat(findCheck(tallGambrelResult, "Overall Height Limit").status()).isEqualTo("FAIL");
    assertThat(findCheck(tallGambrelResult, "Overall Height Limit").requirement())
        .contains("4.00m");

    ShedParameters okPent = params(2.4, 3.0, 2.2, "Lean-To");
    ShedCalculationResult okPentCalc = ShedPlanCalculator.calculate(okPent);
    UkPlanningAssessmentDto okPentResult =
        UkPlanningPermissionEvaluator.evaluate(okPent, okPentCalc, standard);
    assertThat(findCheck(okPentResult, "Overall Height Limit").status()).isEqualTo("PASS");
  }

  @Test
  void failsEavesFrontOfHouseRaisedPlatformAndExcessCurtilage() {
    ShedParameters tallEaves = params(3.0, 4.0, 2.6, "Apex Roof");
    ShedCalculationResult calc = ShedPlanCalculator.calculate(tallEaves);
    UkPlanningInputs failingInputs =
        new UkPlanningInputs(true, false, "none", 20.0, true, true, false);

    UkPlanningAssessmentDto result =
        UkPlanningPermissionEvaluator.evaluate(tallEaves, calc, failingInputs);
    assertThat(result.status()).isEqualTo("PLANNING_PERMISSION_LIKELY_REQUIRED");
    assertThat(findCheck(result, "Eaves Height Limit").status()).isEqualTo("FAIL");
    assertThat(findCheck(result, "Principal Elevation (Front of House)").status())
        .isEqualTo("FAIL");
    assertThat(findCheck(result, "Raised Platform, Veranda, or Balcony").status())
        .isEqualTo("FAIL");
    assertThat(findCheck(result, "Curtilage Coverage (50% Rule)").status()).isEqualTo("FAIL");
    assertThat(result.summary()).contains("4 Class E check(s)");
  }

  @Test
  void returnsAdvisoryWhenGardenAreaMissingAndHandlesDesignatedLandAndListedBuildings() {
    ShedParameters medium = params(3.0, 4.0, 2.2, "Apex Roof"); // 12 m2
    ShedCalculationResult mediumCalc = ShedPlanCalculator.calculate(medium);

    UkPlanningInputs noGarden =
        new UkPlanningInputs(true, false, "none", null, false, false, false);
    UkPlanningAssessmentDto advisoryResult =
        UkPlanningPermissionEvaluator.evaluate(medium, mediumCalc, noGarden);
    assertThat(advisoryResult.status()).isEqualTo("LIKELY_PERMITTED_WITH_CHECKS");
    assertThat(findCheck(advisoryResult, "Curtilage Coverage (50% Rule)").status())
        .isEqualTo("ADVISORY");

    UkPlanningInputs listed =
        new UkPlanningInputs(true, false, "listed_building", 100.0, false, false, false);
    assertThat(
            findCheck(
                    UkPlanningPermissionEvaluator.evaluate(medium, mediumCalc, listed),
                    "Designated Land & Listed Buildings")
                .status())
        .isEqualTo("FAIL");

    UkPlanningInputs designatedFarOver10 =
        new UkPlanningInputs(true, false, "designated_land", 100.0, false, false, true);
    assertThat(
            findCheck(
                    UkPlanningPermissionEvaluator.evaluate(medium, mediumCalc, designatedFarOver10),
                    "Designated Land & Listed Buildings")
                .status())
        .isEqualTo("FAIL");

    UkPlanningInputs designatedNear =
        new UkPlanningInputs(true, false, "designated_land", 100.0, false, false, false);
    UkPlanningAssessmentDto designatedResult =
        UkPlanningPermissionEvaluator.evaluate(medium, mediumCalc, designatedNear);
    assertThat(findCheck(designatedResult, "Designated Land & Listed Buildings").status())
        .isEqualTo("ADVISORY");
    assertThat(designatedResult.status()).isEqualTo("LIKELY_PERMITTED_WITH_CHECKS");
  }

  @Test
  void handlesBuildingRegulationsAreaThresholdsAndCurtilageExact50Percent() {
    // 15 m2 -> ADVISORY (15-30 m2)
    ShedParameters mid = params(3.0, 5.0, 2.2, "Apex Roof");
    ShedCalculationResult midCalc = ShedPlanCalculator.calculate(mid);
    UkPlanningInputs exact50 = new UkPlanningInputs(true, false, "none", 30.0, false, false, false);
    UkPlanningAssessmentDto midResult =
        UkPlanningPermissionEvaluator.evaluate(mid, midCalc, exact50);
    assertThat(findCheck(midResult, "Curtilage Coverage (50% Rule)").status()).isEqualTo("PASS");
    PlanningRuleCheckDto midRegs = findCheck(midResult, "Building Regulations (Separate Check)");
    assertThat(midRegs.status()).isEqualTo("ADVISORY");
    assertThat(midRegs.assessment()).contains("15–30 m2");

    // 32 m2 -> ADVISORY (>30 m2)
    ShedParameters large = params(4.0, 8.0, 2.2, "Apex Roof");
    ShedCalculationResult largeCalc = ShedPlanCalculator.calculate(large);
    UkPlanningInputs largePlot =
        new UkPlanningInputs(true, false, "none", 200.0, false, false, false);
    PlanningRuleCheckDto largeRegs =
        findCheck(
            UkPlanningPermissionEvaluator.evaluate(large, largeCalc, largePlot),
            "Building Regulations (Separate Check)");
    assertThat(largeRegs.status()).isEqualTo("ADVISORY");
    assertThat(largeRegs.assessment()).contains(">30 m2");

    // 10 m2 designated >20m -> ADVISORY (not >10 m2)
    ShedParameters tenM2 = params(2.5, 4.0, 2.2, "Apex Roof");
    ShedCalculationResult tenCalc = ShedPlanCalculator.calculate(tenM2);
    UkPlanningInputs designatedExact10 =
        new UkPlanningInputs(true, false, "designated_land", 100.0, false, false, true);
    assertThat(
            findCheck(
                    UkPlanningPermissionEvaluator.evaluate(tenM2, tenCalc, designatedExact10),
                    "Designated Land & Listed Buildings")
                .status())
        .isEqualTo("ADVISORY");

    // Exact 2.50m eaves passes
    ShedParameters exactEaves = params(2.4, 3.0, 2.5, "Apex Roof");
    ShedCalculationResult exactEavesCalc = ShedPlanCalculator.calculate(exactEaves);
    assertThat(
            findCheck(
                    UkPlanningPermissionEvaluator.evaluate(exactEaves, exactEavesCalc, exact50),
                    "Eaves Height Limit")
                .status())
        .isEqualTo("PASS");
  }
}
