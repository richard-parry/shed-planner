package com.shedplanner.service.service;

import java.util.List;

/**
 * UK BS 5268-7 / TRADA Eurocode 5 C24 47mm regularised softwood span tables for shed floor joists,
 * roof framing, and wall stud sizing.
 */
public final class UkSpanTables {

  private static final String KEY_2X4 = "timber_c24_47x100";
  private static final String LABEL_2X4 = "2x4";

  public static final TimberSection STUD_2X2 =
      new TimberSection("timber_c24_47x47", 47, 47, "2x2", 0.0, 0.0);
  public static final TimberSection STUD_2X3 =
      new TimberSection("timber_c24_47x75", 47, 75, "2x3", 0.0, 0.0);
  public static final TimberSection STUD_2X4 =
      new TimberSection(KEY_2X4, 47, 100, LABEL_2X4, 0.0, 0.0);

  private static final List<TimberSection> FLOOR_JOISTS =
      List.of(
          new TimberSection(KEY_2X4, 47, 100, LABEL_2X4, 2.04, 1.72),
          new TimberSection("timber_c24_47x125", 47, 125, "2x5", 2.66, 2.27),
          new TimberSection("timber_c24_47x150", 47, 150, "2x6", 3.25, 2.79),
          new TimberSection("timber_c24_47x175", 47, 175, "2x7", 3.83, 3.31),
          new TimberSection("timber_c24_47x200", 47, 200, "2x8", 4.39, 3.82),
          new TimberSection("timber_c24_47x225", 47, 225, "2x9", 4.88, 4.29));

  private static final List<TimberSection> FLAT_ROOF_JOISTS =
      List.of(
          new TimberSection(KEY_2X4, 47, 100, LABEL_2X4, 2.13, 1.86),
          new TimberSection("timber_c24_47x125", 47, 125, "2x5", 2.69, 2.35),
          new TimberSection("timber_c24_47x150", 47, 150, "2x6", 3.24, 2.84),
          new TimberSection("timber_c24_47x175", 47, 175, "2x7", 3.79, 3.32),
          new TimberSection("timber_c24_47x200", 47, 200, "2x8", 4.33, 3.79),
          new TimberSection("timber_c24_47x225", 47, 225, "2x9", 4.85, 4.25));

  private static final List<TimberSection> PITCHED_RAFTERS =
      List.of(
          new TimberSection("timber_c24_47x75", 47, 75, "2x3", 1.85, 1.61),
          new TimberSection(KEY_2X4, 47, 100, LABEL_2X4, 2.52, 2.19),
          new TimberSection("timber_c24_47x125", 47, 125, "2x5", 3.16, 2.76),
          new TimberSection("timber_c24_47x150", 47, 150, "2x6", 3.81, 3.33),
          new TimberSection("timber_c24_47x175", 47, 175, "2x7", 4.44, 3.89),
          new TimberSection("timber_c24_47x200", 47, 200, "2x8", 5.05, 4.43));

  private static final StudLimit SMALL_STD_LIMIT = new StudLimit(2.5, 5.0, 2.2);
  private static final StudLimit MEDIUM_STD_LIMIT = new StudLimit(4.0, 12.0, 2.5);
  private static final StudLimit MEDIUM_WIDE_LIMIT = new StudLimit(3.0, 8.0, 2.3);

  private static final double[] STOCK_LENGTHS_M = {2.4, 3.0, 3.6, 4.2, 4.8};
  private static final double MAX_STOCK_LENGTH_M = 4.8;
  private static final double STANDARD_SPACING_M = 400.0;
  private static final double SPAN_EPSILON = 1e-6;

  private UkSpanTables() {}

  public static TimberSection selectFloorJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(FLOOR_JOISTS, clearSpanM, spacingMm);
  }

  public static TimberSection selectFlatRoofJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(FLAT_ROOF_JOISTS, clearSpanM, spacingMm);
  }

  public static TimberSection selectPitchedRoofRafter(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(PITCHED_RAFTERS, clearSpanM, spacingMm);
  }

  public static double maxFloorSpan(int spacingMm) {
    return FLOOR_JOISTS.get(FLOOR_JOISTS.size() - 1).maxSpanForSpacing(spacingMm);
  }

  public static double max2x4FloorSpan(int spacingMm) {
    return FLOOR_JOISTS.get(0).maxSpanForSpacing(spacingMm);
  }

  public static boolean exceedsFlatRoofSingleSpan(double clearSpanM, int spacingMm) {
    double max = FLAT_ROOF_JOISTS.get(FLAT_ROOF_JOISTS.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  public static boolean exceedsPitchedRoofSingleSpan(double clearSpanM, int spacingMm) {
    double max = PITCHED_RAFTERS.get(PITCHED_RAFTERS.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  public static TimberSection selectWallStud(
      double widthM, double lengthM, double heightM, int spacingMm) {
    double maxSide = Math.max(widthM, lengthM);
    double area = widthM * lengthM;
    if (spacingMm <= STANDARD_SPACING_M) {
      if (SMALL_STD_LIMIT.fits(maxSide, area, heightM)) {
        return STUD_2X2;
      }
      return MEDIUM_STD_LIMIT.fits(maxSide, area, heightM) ? STUD_2X3 : STUD_2X4;
    }
    return MEDIUM_WIDE_LIMIT.fits(maxSide, area, heightM) ? STUD_2X3 : STUD_2X4;
  }

  public static double roundToStockLength(double lengthM) {
    for (double stock : STOCK_LENGTHS_M) {
      if (lengthM <= stock + SPAN_EPSILON) {
        return stock;
      }
    }
    return Math.ceil(Math.max(lengthM, MAX_STOCK_LENGTH_M) * 10.0) / 10.0;
  }

  private record StudLimit(double maxSide, double maxArea, double maxHeight) {
    boolean fits(double side, double area, double height) {
      return side <= maxSide + SPAN_EPSILON
          && area <= maxArea + SPAN_EPSILON
          && height <= maxHeight + SPAN_EPSILON;
    }
  }

  public record TimberSection(
      String materialKey,
      int thicknessMm,
      int depthMm,
      String imperialLabel,
      double maxSpan400m,
      double maxSpan600m) {

    public double maxSpanForSpacing(int spacingMm) {
      return spacingMm <= STANDARD_SPACING_M ? maxSpan400m : maxSpan600m;
    }

    public String displayLabel() {
      return thicknessMm + "x" + depthMm + "mm (" + imperialLabel + ") C24";
    }

    private static TimberSection selectFrom(
        List<TimberSection> table, double clearSpanM, int spacingMm) {
      for (TimberSection section : table) {
        if (clearSpanM <= section.maxSpanForSpacing(spacingMm) + SPAN_EPSILON) {
          return section;
        }
      }
      return table.get(table.size() - 1);
    }
  }
}
