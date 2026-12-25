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

  static String formatFeetInches(double meters) {
    long totalInches = Math.round(meters * INCHES_PER_METER);
    long feet = totalInches / INCHES_PER_FOOT;
    long inches = totalInches % INCHES_PER_FOOT;
    return inches == 0 ? feet + "ft" : feet + "ft " + inches + "in";
  }

  static String formatSpacingInches(int spacingMm) {
    return Math.round(spacingMm / MM_PER_INCH) + "in";
  }

  static String formatTimberDual(TimberSection section) {
    return section.thicknessMm() + "x" + section.depthMm() + "mm (" + section.imperialLabel() + ")";
  }

  static String formatThicknessDual(int mm) {
    return switch (mm) {
      case 9 -> "9mm (3/8in)";
      case 18 -> "18mm (3/4in)";
      case 22 -> "22mm (7/8in)";
      default -> String.format(Locale.ROOT, "%dmm (%.1fin)", mm, mm / MM_PER_INCH);
    };
  }

  static String formatDualMeters(double meters) {
    return String.format(Locale.ROOT, "%.1fm (%s)", meters, formatFeetInches(meters));
  }

  static String escapeSvgText(String raw) {
    return raw.replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "");
  }

  static long toSqFt(int areaM2) {
    return Math.round(areaM2 * SQFT_PER_SQM);
  }
}
