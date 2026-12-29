package com.shedplanner.planner.service;

import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.util.Locale;

/** Pure unit formatting helper producing dual metric and imperial labels for structural SVGs. */
final class UnitFormatSupport {

  private static final double INCHES_PER_METER = 39.370_078_740_157_48;
  private static final long INCHES_PER_FOOT = 12L;
  private static final double MM_PER_INCH = 25.4;
  private static final double SQFT_PER_SQM = 10.763_910_416_7;

  private UnitFormatSupport() {}

  /**
   * Formats a length in metres as an imperial feet-and-inches label rounded to the nearest inch.
   *
   * <p>Used when building dual metric/imperial labels for structural SVG annotations. Converts
   * {@code meters} to total rounded inches via {@link #INCHES_PER_METER}, splits by {@link
   * #INCHES_PER_FOOT} (12), and omits {@code 0in} when inches divide evenly into whole feet.
   *
   * @param meters length in metres
   * @return formatted feet-and-inches string (e.g., {@code "8ft"} or {@code "8ft 6in"})
   */
  static String formatFeetInches(double meters) {
    long totalInches = Math.round(meters * INCHES_PER_METER);
    long feet = totalInches / INCHES_PER_FOOT;
    long inches = totalInches % INCHES_PER_FOOT;
    return inches == 0 ? feet + "ft" : feet + "ft " + inches + "in";
  }

  /**
   * Formats a millimetre centre spacing as a rounded whole-inch label.
   *
   * <p>Divides {@code spacingMm} by {@link #MM_PER_INCH} (25.4), rounds to the nearest integer, and
   * appends {@code "in"} (e.g., {@code "16in"} or {@code "24in"}).
   *
   * @param spacingMm framing centre-to-centre spacing in millimetres
   * @return rounded imperial spacing label in inches
   */
  static String formatSpacingInches(int spacingMm) {
    return Math.round(spacingMm / MM_PER_INCH) + "in";
  }

  /**
   * Formats a {@code TimberSection} as a dual metric and imperial dimension label without grade
   * suffix.
   *
   * <p>Combines {@code thicknessMm}, {@code depthMm}, and {@code imperialLabel} into {@code
   * "47x100mm (2x4)"} for compact diagram callouts.
   *
   * @param section timber section whose cross-section dimensions should be formatted
   * @return dual metric/imperial timber size string
   */
  static String formatTimberDual(TimberSection section) {
    return section.thicknessMm() + "x" + section.depthMm() + "mm (" + section.imperialLabel() + ")";
  }

  /**
   * Formats a board or cladding thickness in millimetres as a dual metric/imperial label.
   *
   * <p>Maps common UK sheet thicknesses ({@code 9}, {@code 18}, {@code 22} mm) to exact fractional
   * inch equivalents ({@code 3/8in}, {@code 3/4in}, {@code 7/8in}) and formats any other thickness
   * using {@code mm / MM_PER_INCH} to one decimal place.
   *
   * @param mm thickness in millimetres
   * @return dual thickness label (e.g., {@code "18mm (3/4in)"})
   */
  static String formatThicknessDual(int mm) {
    return switch (mm) {
      case 9 -> "9mm (3/8in)";
      case 18 -> "18mm (3/4in)";
      case 22 -> "22mm (7/8in)";
      default -> String.format(Locale.ROOT, "%dmm (%.1fin)", mm, mm / MM_PER_INCH);
    };
  }

  /**
   * Formats a length in metres alongside its feet-and-inches equivalent.
   *
   * <p>Formats {@code meters} to one decimal place using {@code Locale.ROOT} and appends {@link
   * #formatFeetInches(double)} in parentheses.
   *
   * @param meters length in metres
   * @return dual metric and imperial length label (e.g., {@code "2.4m (7ft 10in)"})
   */
  static String formatDualMeters(double meters) {
    return String.format(Locale.ROOT, "%.1fm (%s)", meters, formatFeetInches(meters));
  }

  /**
   * Escapes XML/SVG-special characters in dynamic text before embedding inside SVG elements.
   *
   * <p>Replaces {@code &}, {@code <}, {@code >}, and {@code "} with XML character entities and
   * strips single quotes ({@code '}) because SVG attributes in this package use single-quoted
   * literals.
   *
   * @param raw unescaped label or user-supplied text
   * @return XML-safe string suitable for SVG text nodes and attributes
   */
  static String escapeSvgText(String raw) {
    return raw.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "");
  }

  /**
   * Converts an integer area in square metres to rounded square feet.
   *
   * <p>Multiplies {@code areaM2} by {@link #SQFT_PER_SQM} and rounds to the nearest whole square
   * foot.
   *
   * @param areaM2 area in square metres
   * @return rounded area in square feet
   */
  static long toSqFt(int areaM2) {
    return Math.round(areaM2 * SQFT_PER_SQM);
  }
}
