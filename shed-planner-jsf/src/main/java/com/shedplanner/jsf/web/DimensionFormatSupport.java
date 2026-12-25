package com.shedplanner.jsf.web;

import java.util.Locale;

/** Pure display formatting helpers for shed dimensions and areas across unit systems. */
final class DimensionFormatSupport {

  private static final double SQ_FT_PER_SQ_M = 10.763_910_4;

  private DimensionFormatSupport() {}

  static String formatRangeHint(String unit, double minM, double maxM) {
    String normalized = DimensionUnitConverter.normalizeUnit(unit);
    if (DimensionUnitConverter.UNIT_MILLIMETRES.equals(normalized)) {
      return Math.round(minM * 1000.0) + "–" + Math.round(maxM * 1000.0) + " mm";
    }
    if (DimensionUnitConverter.UNIT_FEET_INCHES.equals(normalized)) {
      return DimensionUnitConverter.formatFeetInches(minM)
          + " – "
          + DimensionUnitConverter.formatFeetInches(maxM);
    }
    return DimensionUnitConverter.formatCanonicalMeters(minM)
        + "–"
        + DimensionUnitConverter.formatCanonicalMeters(maxM)
        + " m";
  }

  static String formatReadout(double meters, String unit) {
    String normalized = DimensionUnitConverter.normalizeUnit(unit);
    if (DimensionUnitConverter.UNIT_MILLIMETRES.equals(normalized)) {
      return Math.round(meters * 1000.0) + " mm";
    }
    if (DimensionUnitConverter.UNIT_FEET_INCHES.equals(normalized)) {
      return DimensionUnitConverter.formatFeetInches(meters);
    }
    return String.format(Locale.ROOT, "%.2f m", meters);
  }

  static String formatAreaReadout(double areaM2, String unit) {
    if (DimensionUnitConverter.UNIT_FEET_INCHES.equals(
        DimensionUnitConverter.normalizeUnit(unit))) {
      return String.format(Locale.ROOT, "%.1f sq ft (%.2f m²)", areaM2 * SQ_FT_PER_SQ_M, areaM2);
    }
    return String.format(Locale.ROOT, "%.2f m²", areaM2);
  }

  static String unitSuffix(String unit) {
    return switch (DimensionUnitConverter.normalizeUnit(unit)) {
      case DimensionUnitConverter.UNIT_MILLIMETRES -> "mm";
      case DimensionUnitConverter.UNIT_FEET_INCHES -> "ft/in";
      default -> "m";
    };
  }
}
