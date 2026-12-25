package com.shedplanner.jsf.web;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Converts shed dimensions between canonical metres and display units (m, ft/in, mm). */
final class DimensionUnitConverter {

  static final String UNIT_METRES = "METRES";
  static final String UNIT_FEET_INCHES = "FEET_INCHES";
  static final String UNIT_MILLIMETRES = "MILLIMETRES";

  static final double DEFAULT_WIDTH_M = 2.4;
  static final double DEFAULT_LENGTH_M = 3.0;
  static final double DEFAULT_HEIGHT_M = 2.2;
  static final double MIN_DIMENSION_M = 1.0;
  static final double MAX_WIDTH_M = 12.0;
  static final double MAX_LENGTH_M = 20.0;
  static final double MIN_HEIGHT_M = 1.8;
  static final double MAX_HEIGHT_M = 4.0;

  private static final double METRES_PER_INCH = 0.0254;
  private static final int INCHES_PER_FOOT = 12;
  private static final double STEP_METRES = 0.1;
  private static final int STEP_INCHES_PLAN = 6;
  private static final int STEP_INCHES_HEIGHT = 3;
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';
  private static final Pattern FEET_INCHES_PATTERN =
      Pattern.compile(
          "^\\s*(\\d+(?:\\.\\d+)?)\\s*(?:'|ft|feet)\\s*(?:(\\d+(?:\\.\\d+)?)\\s*(?:\"|in|inches)?)?\\s*$",
          Pattern.CASE_INSENSITIVE);

  private DimensionUnitConverter() {}

  static String normalizeUnit(String raw) {
    if (raw == null || raw.isBlank()) {
      return UNIT_METRES;
    }
    String trimmed = toAsciiUpper(raw.trim());
    if (UNIT_FEET_INCHES.equals(trimmed) || UNIT_MILLIMETRES.equals(trimmed)) {
      return trimmed;
    }
    return UNIT_METRES;
  }

  static String formatCanonicalMeters(double meters) {
    double rounded = Math.round(meters * 100.0) / 100.0;
    String formatted = String.format(Locale.ROOT, "%.2f", rounded);
    return formatted.endsWith("0") ? formatted.substring(0, formatted.length() - 1) : formatted;
  }

  static String formatForInput(double meters, String unit) {
    String normalized = normalizeUnit(unit);
    if (UNIT_MILLIMETRES.equals(normalized)) {
      return Long.toString(Math.round(meters * 1000.0));
    }
    if (UNIT_FEET_INCHES.equals(normalized)) {
      return formatFeetInches(meters);
    }
    return formatCanonicalMeters(meters);
  }

  static double parseToCanonicalMeters(
      String raw, String unit, double minM, double maxM, double fallbackM) {
    if (raw == null || raw.isBlank()) {
      return fallbackM;
    }
    String normalized = normalizeUnit(unit);
    String trimmed = raw.trim();
    Double parsed =
        UNIT_FEET_INCHES.equals(normalized)
            ? parseFeetOrInches(trimmed)
            : parseNumericValue(trimmed);
    if (parsed == null || !Double.isFinite(parsed) || parsed <= 0.0) {
      return fallbackM;
    }
    double meters = UNIT_MILLIMETRES.equals(normalized) ? parsed / 1000.0 : parsed;
    return Math.max(minM, Math.min(maxM, meters));
  }

  static double stepCanonicalMeters(
      double currentM, String unit, int direction, boolean isHeight, double minM, double maxM) {
    int sign = direction < 0 ? -1 : 1;
    if (UNIT_FEET_INCHES.equals(normalizeUnit(unit))) {
      long currentInches = Math.round(currentM / METRES_PER_INCH);
      int stepIn = isHeight ? STEP_INCHES_HEIGHT : STEP_INCHES_PLAN;
      double stepped = (currentInches + (long) sign * stepIn) * METRES_PER_INCH;
      return Math.round(Math.max(minM, Math.min(maxM, stepped)) * 100.0) / 100.0;
    }
    double stepped = Math.round((currentM + sign * STEP_METRES) * 100.0) / 100.0;
    return Math.max(minM, Math.min(maxM, stepped));
  }

  static String formatFeetInches(double meters) {
    long totalInches = Math.round(meters / METRES_PER_INCH);
    long feet = totalInches / INCHES_PER_FOOT;
    long inches = totalInches % INCHES_PER_FOOT;
    return feet + "' " + inches + "\"";
  }

  private static String toAsciiUpper(String raw) {
    StringBuilder sb = new StringBuilder(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      char ch = raw.charAt(i);
      sb.append(ch >= 'a' && ch <= 'z' ? (char) (ch - ASCII_CASE_OFFSET) : ch);
    }
    return sb.toString();
  }

  private static Double parseFeetOrInches(String raw) {
    Matcher matcher = FEET_INCHES_PATTERN.matcher(raw);
    if (matcher.matches()) {
      double feet = Double.parseDouble(matcher.group(1));
      double inches = matcher.group(2) == null ? 0.0 : Double.parseDouble(matcher.group(2));
      return (feet * INCHES_PER_FOOT + inches) * METRES_PER_INCH;
    }
    Double numericFeet = parseNumericValue(raw);
    return numericFeet == null ? null : numericFeet * INCHES_PER_FOOT * METRES_PER_INCH;
  }

  private static Double parseNumericValue(String raw) {
    try {
      return Double.parseDouble(raw);
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
