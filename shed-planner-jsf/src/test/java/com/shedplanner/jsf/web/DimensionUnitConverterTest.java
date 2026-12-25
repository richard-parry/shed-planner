package com.shedplanner.jsf.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class DimensionUnitConverterTest {

  @Test
  void normalizesUnitsAndFormatsCanonicalMeters() {
    assertThat(DimensionUnitConverter.normalizeUnit(null)).isEqualTo("METRES");
    assertThat(DimensionUnitConverter.normalizeUnit("  ")).isEqualTo("METRES");
    assertThat(DimensionUnitConverter.normalizeUnit("feet_inches")).isEqualTo("FEET_INCHES");
    assertThat(DimensionUnitConverter.normalizeUnit("MILLIMETRES")).isEqualTo("MILLIMETRES");
    assertThat(DimensionUnitConverter.normalizeUnit("unknown")).isEqualTo("METRES");

    assertThat(DimensionUnitConverter.formatCanonicalMeters(2.4)).isEqualTo("2.4");
    assertThat(DimensionUnitConverter.formatCanonicalMeters(2.444)).isEqualTo("2.44");
    assertThat(DimensionUnitConverter.formatCanonicalMeters(3.0)).isEqualTo("3.0");
  }

  @Test
  void formatsAndParsesAcrossAllUnits() {
    assertThat(DimensionUnitConverter.formatForInput(2.4, "METRES")).isEqualTo("2.4");
    assertThat(DimensionUnitConverter.formatForInput(2.4, "MILLIMETRES")).isEqualTo("2400");
    assertThat(DimensionUnitConverter.formatForInput(2.44, "FEET_INCHES")).isEqualTo("8' 0\"");

    assertThat(DimensionUnitConverter.parseToCanonicalMeters("3.2", "METRES", 1.0, 12.0, 2.4))
        .isCloseTo(3.2, within(0.001));
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("0.5", "METRES", 1.0, 12.0, 2.4))
        .isEqualTo(1.0);
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("15.0", "METRES", 1.0, 12.0, 2.4))
        .isEqualTo(12.0);
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("2400", "MILLIMETRES", 1.0, 12.0, 2.4))
        .isCloseTo(2.4, within(0.001));
    assertThat(
            DimensionUnitConverter.parseToCanonicalMeters("8' 6\"", "FEET_INCHES", 1.0, 12.0, 2.4))
        .isCloseTo(2.5908, within(0.001));
    assertThat(
            DimensionUnitConverter.parseToCanonicalMeters("10 ft", "FEET_INCHES", 1.0, 12.0, 2.4))
        .isCloseTo(3.048, within(0.001));
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("8.0", "FEET_INCHES", 1.0, 12.0, 2.4))
        .isCloseTo(2.4384, within(0.001));
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("", "METRES", 1.0, 12.0, 2.4))
        .isEqualTo(2.4);
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("-2", "METRES", 1.0, 12.0, 2.4))
        .isEqualTo(2.4);
    assertThat(DimensionUnitConverter.parseToCanonicalMeters("abc", "FEET_INCHES", 1.0, 12.0, 2.4))
        .isEqualTo(2.4);
  }

  @Test
  void stepsClampsAndFormatsHintsAndReadouts() {
    assertThat(DimensionUnitConverter.stepCanonicalMeters(2.4, "METRES", 1, false, 1.0, 12.0))
        .isEqualTo(2.5);
    assertThat(DimensionUnitConverter.stepCanonicalMeters(1.0, "METRES", -1, false, 1.0, 12.0))
        .isEqualTo(1.0);
    assertThat(DimensionUnitConverter.stepCanonicalMeters(2.44, "FEET_INCHES", 1, false, 1.0, 12.0))
        .isCloseTo(2.59, within(0.01));
    assertThat(DimensionUnitConverter.stepCanonicalMeters(2.2, "FEET_INCHES", -1, true, 1.8, 4.0))
        .isCloseTo(2.13, within(0.01));

    assertThat(DimensionFormatSupport.formatRangeHint("METRES", 1.0, 12.0)).isEqualTo("1.0–12.0 m");
    assertThat(DimensionFormatSupport.formatRangeHint("MILLIMETRES", 1.0, 12.0))
        .isEqualTo("1000–12000 mm");
    assertThat(DimensionFormatSupport.formatRangeHint("FEET_INCHES", 1.0, 12.0))
        .contains("3' 3\"")
        .contains("39' 4\"");

    assertThat(DimensionFormatSupport.formatReadout(2.4, "METRES")).isEqualTo("2.40 m");
    assertThat(DimensionFormatSupport.formatReadout(2.4, "MILLIMETRES")).isEqualTo("2400 mm");
    assertThat(DimensionFormatSupport.formatReadout(2.44, "FEET_INCHES")).isEqualTo("8' 0\"");

    assertThat(DimensionFormatSupport.formatAreaReadout(7.2, "METRES")).isEqualTo("7.20 m²");
    assertThat(DimensionFormatSupport.formatAreaReadout(7.2, "FEET_INCHES"))
        .contains("77.5 sq ft")
        .contains("7.20 m²");

    assertThat(DimensionFormatSupport.unitSuffix("METRES")).isEqualTo("m");
    assertThat(DimensionFormatSupport.unitSuffix("MILLIMETRES")).isEqualTo("mm");
    assertThat(DimensionFormatSupport.unitSuffix("FEET_INCHES")).isEqualTo("ft/in");
  }
}
