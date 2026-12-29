package com.shedplanner.jsf.web;

import java.util.Locale;

/** Pure display formatting helpers for shed dimensions and areas across unit systems. */
final class DimensionFormatSupport {

  private static final double SQ_FT_PER_SQ_M = 10.763_910_4;

  private DimensionFormatSupport() {}

  /**
   * Formats an allowed minimum-to-maximum dimension range in the user's selected display unit.
   *
   * <p>Used as helper/validation text beside shed width, length, and height inputs. Normalizes
   * {@code unit} with {@link DimensionUnitConverter#normalizeUnit(String)}: renders rounded
   * millimetre bounds for {@code MILLIMETRES}, feet-and-inches bounds via {@code formatFeetInches}
   * for {@code FEET_INCHES}, or canonical metre bounds via {@code formatCanonicalMeters} otherwise.
   *
   * @param unit raw dimension unit preference (e.g., {@code METRES}, {@code FEET_INCHES}, {@code
   *     MILLIMETRES})
   * @param minM minimum allowed dimension in metres
   * @param maxM maximum allowed dimension in metres
   * @return formatted min-to-max range string with unit suffix
   */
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

  /**
   * Formats a single dimension value from metres into the requested display unit.
   *
   * <p>Used for live summary readouts and dimension badges in the UI. Normalizes {@code unit} and
   * outputs rounded whole millimetres for {@code MILLIMETRES}, feet-and-inches notation for {@code
   * FEET_INCHES}, or two-decimal-place metres using {@link Locale#ROOT} otherwise.
   *
   * @param meters dimension value in canonical metres
   * @param unit raw dimension unit preference
   * @return formatted dimension string with unit indicator
   */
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

  /**
   * Formats a shed floor area in square metres, adding square feet when imperial units are active.
   *
   * <p>Used in dimension summary cards and UK planning guidance readouts. When normalized {@code
   * unit} equals {@code FEET_INCHES}, multiplies {@code areaM2} by {@code SQ_FT_PER_SQ_M} and
   * formats {@code "<sq ft> sq ft (<m2> m²)"}; otherwise formats {@code "<m2> m²"} to two decimal
   * places using {@link Locale#ROOT}.
   *
   * @param areaM2 floor area in square metres
   * @param unit raw dimension unit preference
   * @return formatted area readout string
   */
  static String formatAreaReadout(double areaM2, String unit) {
    if (DimensionUnitConverter.UNIT_FEET_INCHES.equals(
        DimensionUnitConverter.normalizeUnit(unit))) {
      return String.format(Locale.ROOT, "%.1f sq ft (%.2f m²)", areaM2 * SQ_FT_PER_SQ_M, areaM2);
    }
    return String.format(Locale.ROOT, "%.2f m²", areaM2);
  }

  /**
   * Returns the short unit suffix label corresponding to a dimension unit preference.
   *
   * <p>Used next to numeric inputs and dimension captions. Normalizes {@code unit} and maps {@code
   * MILLIMETRES} to {@code "mm"}, {@code FEET_INCHES} to {@code "ft/in"}, and any other value to
   * {@code "m"}.
   *
   * @param unit raw dimension unit preference
   * @return compact display unit suffix ({@code "mm"}, {@code "ft/in"}, or {@code "m"})
   */
  static String unitSuffix(String unit) {
    return switch (DimensionUnitConverter.normalizeUnit(unit)) {
      case DimensionUnitConverter.UNIT_MILLIMETRES -> "mm";
      case DimensionUnitConverter.UNIT_FEET_INCHES -> "ft/in";
      default -> "m";
    };
  }
}
