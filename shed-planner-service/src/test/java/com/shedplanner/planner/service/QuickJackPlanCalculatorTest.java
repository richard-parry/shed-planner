package com.shedplanner.planner.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.shedplanner.planner.service.ShedCalculationResult.QuickJackSpec;
import org.junit.jupiter.api.Test;

class QuickJackPlanCalculatorTest {

  private static ShedParameters params(
      double width,
      double length,
      String cladding,
      String roofing,
      String floorDecking,
      String floorStrategy) {
    return new ShedParameters(
        width,
        length,
        2.2,
        "QuickJack Pro (Soft Surfaces)",
        "Apex Roof",
        cladding,
        roofing,
        400,
        floorDecking,
        floorStrategy);
  }

  @Test
  void computesBracketBreakdownsAcrossGridSizes() {
    ShedParameters base =
        params(2.4, 3.0, "Tongue and Groove", "Felt", "18mm OSB", "Deeper Timber Joists");

    QuickJackSpec g2x2 = QuickJackPlanCalculator.calculate(base, 6.0, 20.0, 8.0, 2, 2);
    assertThat(g2x2.totalJacks()).isEqualTo(4);
    assertThat(g2x2.cornerBrackets()).isEqualTo(4);
    assertThat(g2x2.tBrackets()).isZero();
    assertThat(g2x2.crossBrackets()).isZero();

    QuickJackSpec g2x3 = QuickJackPlanCalculator.calculate(base, 7.2, 24.0, 9.0, 2, 3);
    assertThat(g2x3.totalJacks()).isEqualTo(6);
    assertThat(g2x3.cornerBrackets()).isEqualTo(4);
    assertThat(g2x3.tBrackets()).isEqualTo(2);
    assertThat(g2x3.crossBrackets()).isZero();

    QuickJackSpec g3x3 = QuickJackPlanCalculator.calculate(base, 9.0, 30.0, 12.0, 3, 3);
    assertThat(g3x3.totalJacks()).isEqualTo(9);
    assertThat(g3x3.cornerBrackets()).isEqualTo(4);
    assertThat(g3x3.tBrackets()).isEqualTo(4);
    assertThat(g3x3.crossBrackets()).isEqualTo(1);

    QuickJackSpec g3x5 = QuickJackPlanCalculator.calculate(base, 18.0, 42.0, 24.0, 3, 5);
    assertThat(g3x5.totalJacks()).isEqualTo(15);
    assertThat(g3x5.cornerBrackets()).isEqualTo(4);
    assertThat(g3x5.tBrackets()).isEqualTo(8);
    assertThat(g3x5.crossBrackets()).isEqualTo(3);
  }

  @Test
  void scalesBasePlateTierWithLoadAndFlagsCapacityExceeded() {
    ShedParameters light = params(2.0, 2.0, "Metal", "EPDM", "18mm OSB", "More Ground Supports");
    QuickJackSpec plate6 = QuickJackPlanCalculator.calculate(light, 4.0, 15.0, 5.0, 3, 3);
    assertThat(plate6.basePlateKey()).isEqualTo(QuickJackPlanCalculator.KEY_PLATE_6IN);
    assertThat(plate6.basePlateSizeInches()).isEqualTo(6);
    assertThat(plate6.basePlateSizeMm()).isEqualTo(150);
    assertThat(plate6.maxLoadPerJackKg()).isEqualTo(275);
    assertThat(plate6.exceedsPlateCapacity()).isFalse();

    ShedParameters medium =
        params(2.4, 3.0, "Tongue and Groove", "Felt", "18mm OSB", "Deeper Timber Joists");
    QuickJackSpec plate8 = QuickJackPlanCalculator.calculate(medium, 7.2, 22.0, 9.0, 2, 3);
    assertThat(plate8.basePlateKey()).isEqualTo(QuickJackPlanCalculator.KEY_PLATE_8IN);
    assertThat(plate8.basePlateSizeInches()).isEqualTo(8);
    assertThat(plate8.basePlateSizeMm()).isEqualTo(200);
    assertThat(plate8.exceedsPlateCapacity()).isFalse();

    ShedParameters heavy =
        params(3.6, 4.0, "Log", "Felt Shingles", "22mm Flooring Boards", "Deeper Timber Joists");
    QuickJackSpec plate10 = QuickJackPlanCalculator.calculate(heavy, 14.4, 32.0, 14.0, 2, 3);
    assertThat(plate10.basePlateKey()).isEqualTo(QuickJackPlanCalculator.KEY_PLATE_10IN);
    assertThat(plate10.basePlateSizeInches()).isEqualTo(10);
    assertThat(plate10.basePlateSizeMm()).isEqualTo(250);
    assertThat(plate10.exceedsPlateCapacity()).isFalse();

    QuickJackSpec plate12 = QuickJackPlanCalculator.calculate(heavy, 10.0, 24.0, 14.0, 2, 2);
    assertThat(plate12.basePlateKey()).isEqualTo(QuickJackPlanCalculator.KEY_PLATE_12IN);
    assertThat(plate12.basePlateSizeInches()).isEqualTo(12);
    assertThat(plate12.basePlateSizeMm()).isEqualTo(300);
    assertThat(plate12.maxLoadPerJackKg()).isEqualTo(1000);
    assertThat(plate12.exceedsPlateCapacity()).isFalse();

    QuickJackSpec overloaded = QuickJackPlanCalculator.calculate(heavy, 24.0, 44.0, 30.0, 2, 2);
    assertThat(overloaded.basePlateKey()).isEqualTo(QuickJackPlanCalculator.KEY_PLATE_12IN);
    assertThat(overloaded.exceedsPlateCapacity()).isTrue();
  }

  @Test
  void reducesLoadPerJackAndPlateSizeWithMoreGroundSupports() {
    ShedCalculationResult fewer =
        ShedPlanCalculator.calculate(
            params(
                4.0, 3.0, "Log", "Felt Shingles", "22mm Flooring Boards", "Deeper Timber Joists"));
    ShedCalculationResult more =
        ShedPlanCalculator.calculate(
            params(
                4.0, 3.0, "Log", "Felt Shingles", "22mm Flooring Boards", "More Ground Supports"));

    assertThat(more.quickJackSpec().totalJacks()).isGreaterThan(fewer.quickJackSpec().totalJacks());
    assertThat(more.quickJackSpec().loadPerJackKg())
        .isLessThan(fewer.quickJackSpec().loadPerJackKg());
    assertThat(more.quickJackSpec().basePlateSizeInches())
        .isLessThan(fewer.quickJackSpec().basePlateSizeInches());
  }
}
