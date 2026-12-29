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

  /**
   * Normalizes a raw display-unit string to one of the supported unit constants.
   *
   * <p>Used whenever user input or stored unit preferences are read before formatting or parsing
   * shed dimensions.
   *
   * <p>Implementation: returns {@link #UNIT_METRES} when {@code raw} is {@code null} or blank;
   * otherwise trims whitespace, converts ASCII lowercase characters to uppercase via {@link
   * #toAsciiUpper(String)}, and returns the value if it matches {@link #UNIT_FEET_INCHES} or {@link
   * #UNIT_MILLIMETRES}, falling back to {@link #UNIT_METRES} for any other value.
   *
   * @param raw raw unit string supplied by the UI or persisted state
   * @return canonical unit constant ({@link #UNIT_METRES}, {@link #UNIT_FEET_INCHES}, or {@link
   *     #UNIT_MILLIMETRES})
   */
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

  /**
   * Formats a metric dimension value for canonical project-parameter storage.
   *
   * <p>Used when persisting or rendering metre-based dimensions without trailing unnecessary zeros
   * in the hundredths place.
   *
   * <p>Implementation: rounds {@code meters} to two decimal places ({@code Math.round(meters *
   * 100.0) / 100.0}), formats with {@code Locale.ROOT} using {@code "%.2f"}, and strips a trailing
   * {@code '0'} character when present so whole tenths display with a single decimal digit.
   *
   * @param meters dimension value in metres
   * @return formatted canonical metre string (for example {@code "2.4"} or {@code "2.25"})
   */
  static String formatCanonicalMeters(double meters) {
    double rounded = Math.round(meters * 100.0) / 100.0;
    String formatted = String.format(Locale.ROOT, "%.2f", rounded);
    return formatted.endsWith("0") ? formatted.substring(0, formatted.length() - 1) : formatted;
  }

  /**
   * Formats a metric dimension value into the string representation expected by the active input
   * unit.
   *
   * <p>Used to populate JSF dimension input fields when switching units or loading existing values.
   *
   * <p>Implementation: normalizes {@code unit} via {@link #normalizeUnit(String)}; converts to
   * rounded integer millimetres ({@code meters * 1000.0}) for {@link #UNIT_MILLIMETRES}, delegates
   * to {@link #formatFeetInches(double)} for {@link #UNIT_FEET_INCHES}, and delegates to {@link
   * #formatCanonicalMeters(double)} for metres.
   *
   * @param meters dimension value in metres
   * @param unit display unit identifier
   * @return dimension text formatted for the target unit
   */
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

  /**
   * Parses a user-entered dimension string in the given unit into a clamped canonical metre value.
   *
   * <p>Used during form binding and stepper updates to convert arbitrary unit inputs back into
   * validated metric dimensions.
   *
   * <p>Implementation: returns {@code fallbackM} when {@code raw} is {@code null} or blank.
   * Normalizes {@code unit} via {@link #normalizeUnit(String)}, then parses trimmed input using
   * {@link #parseFeetOrInches(String)} for feet/inches or {@link #parseNumericValue(String)}
   * otherwise. Rejects non-finite or non-positive results ({@code <= 0.0}) by returning {@code
   * fallbackM}, divides millimetres by {@code 1000.0}, and clamps the result to {@code [minM,
   * maxM]}.
   *
   * @param raw user-supplied dimension text
   * @param unit active display unit identifier
   * @param minM minimum allowed dimension in metres
   * @param maxM maximum allowed dimension in metres
   * @param fallbackM default metre value returned when parsing fails or yields a non-positive value
   * @return validated dimension in metres clamped between {@code minM} and {@code maxM}
   */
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

  /**
   * Increments or decrements a metric dimension by one unit-appropriate step within bounds.
   *
   * <p>Used by UI +/- stepper buttons so adjustments align with natural increments in the user's
   * chosen measurement system.
   *
   * <p>Implementation: determines step sign from {@code direction} ({@code -1} if negative, {@code
   * +1} otherwise). When {@code unit} normalizes to {@link #UNIT_FEET_INCHES}, converts {@code
   * currentM} to the nearest whole inch using {@link #METRES_PER_INCH}, adds 3 inches (for height)
   * or 6 inches (for plan dimensions), converts back to metres, clamps to {@code [minM, maxM]}, and
   * rounds to two decimal places. For metric units, adds {@code +/- 0.1m}, rounds to two decimal
   * places, and clamps to {@code [minM, maxM]}.
   *
   * @param currentM current dimension in metres
   * @param unit active display unit identifier
   * @param direction step direction (negative to decrease, zero or positive to increase)
   * @param isHeight {@code true} when stepping eaves/wall height (3-inch imperial step), {@code
   *     false} for plan width/length (6-inch imperial step)
   * @param minM minimum allowed dimension in metres
   * @param maxM maximum allowed dimension in metres
   * @return stepped dimension in metres clamped to {@code [minM, maxM]}
   */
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

  /**
   * Formats a metric length into a rounded feet-and-inches display string.
   *
   * <p>Used for rendering imperial dimension inputs and readouts such as {@code 8' 0"}.
   *
   * <p>Implementation: divides {@code meters} by {@link #METRES_PER_INCH} and rounds to the nearest
   * whole inch, then splits total inches by {@link #INCHES_PER_FOOT} via integer division and
   * modulo into {@code <feet>' <inches>"}.
   *
   * @param meters dimension value in metres
   * @return formatted feet-and-inches string
   */
  static String formatFeetInches(double meters) {
    long totalInches = Math.round(meters / METRES_PER_INCH);
    long feet = totalInches / INCHES_PER_FOOT;
    long inches = totalInches % INCHES_PER_FOOT;
    return feet + "' " + inches + "\"";
  }

  /**
   * Converts ASCII lowercase letters in a non-null string to uppercase without locale sensitivity.
   *
   * <p>Used by {@link #normalizeUnit(String)} so unit comparisons avoid locale-dependent case
   * rules.
   *
   * <p>Implementation: iterates character by character and subtracts {@link #ASCII_CASE_OFFSET}
   * from any character in {@code 'a'..'z'}, leaving all other characters unchanged.
   *
   * @param raw non-null source string
   * @return string with ASCII lowercase characters converted to uppercase
   */
  private static String toAsciiUpper(String raw) {
    StringBuilder sb = new StringBuilder(raw.length());
    for (int i = 0; i < raw.length(); i++) {
      char ch = raw.charAt(i);
      sb.append(ch >= 'a' && ch <= 'z' ? (char) (ch - ASCII_CASE_OFFSET) : ch);
    }
    return sb.toString();
  }

  /**
   * Parses an imperial feet/inches expression or bare numeric feet value into metres.
   *
   * <p>Used by {@link #parseToCanonicalMeters(String, String, double, double, double)} when the
   * active unit is {@link #UNIT_FEET_INCHES}.
   *
   * <p>Implementation: matches {@code raw} against {@link #FEET_INCHES_PATTERN} (supporting decimal
   * feet with optional inches via {@code '}, {@code ft}, {@code feet}, {@code "}, {@code in},
   * {@code inches}); if matched, converts {@code (feet * 12 + inches) * METRES_PER_INCH}. Otherwise
   * falls back to {@link #parseNumericValue(String)} and treats a plain number as feet.
   *
   * @param raw trimmed imperial dimension string
   * @return parsed length in metres, or {@code null} if {@code raw} cannot be parsed
   */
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

  /**
   * Safely parses a decimal string into a {@link Double} without propagating format exceptions.
   *
   * <p>Used as a shared numeric parsing helper for metre, millimetre, and plain-feet inputs.
   *
   * <p>Implementation: delegates to {@link Double#parseDouble(String)} inside a {@code try/catch}
   * block and returns {@code null} when a {@link NumberFormatException} is thrown.
   *
   * @param raw trimmed numeric text
   * @return parsed {@link Double}, or {@code null} if invalid
   */
  private static Double parseNumericValue(String raw) {
    try {
      return Double.parseDouble(raw);
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
