package com.shedplanner.planner.service;

import com.shedplanner.planner.config.YamlLookupLoader;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

/**
 * UK BS 5268-7 / TRADA Eurocode 5 C24 47mm regularised softwood span tables loaded from {@code
 * lookups/uk-span-tables.yml}.
 */
public final class UkSpanTables {

  static final AtomicReference<UkSpanTableData> DATA =
      new AtomicReference<>(
          YamlLookupLoader.loadClasspath("lookups/uk-span-tables.yml", UkSpanTableData.class));

  public static final TimberSection STUD_2X2 = DATA.get().wallStuds().stud2x2();
  public static final TimberSection STUD_2X3 = DATA.get().wallStuds().stud2x3();
  public static final TimberSection STUD_2X4 = DATA.get().wallStuds().stud2x4();

  private static final double STANDARD_SPACING_M = 400.0;
  private static final double SPAN_EPSILON = 1e-6;

  private UkSpanTables() {}

  static UkSpanTableData current() {
    return DATA.get();
  }

  public static TimberSection selectFloorJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().floorJoists(), clearSpanM, spacingMm);
  }

  public static TimberSection selectFlatRoofJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().flatRoofJoists(), clearSpanM, spacingMm);
  }

  public static TimberSection selectPitchedRoofRafter(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().pitchedRafters(), clearSpanM, spacingMm);
  }

  public static double maxFloorSpan(int spacingMm) {
    List<TimberSection> joists = DATA.get().floorJoists();
    return joists.get(joists.size() - 1).maxSpanForSpacing(spacingMm);
  }

  public static double max2x4FloorSpan(int spacingMm) {
    return DATA.get().floorJoists().get(0).maxSpanForSpacing(spacingMm);
  }

  public static boolean exceedsFlatRoofSingleSpan(double clearSpanM, int spacingMm) {
    List<TimberSection> joists = DATA.get().flatRoofJoists();
    double max = joists.get(joists.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  public static boolean exceedsPitchedRoofSingleSpan(double clearSpanM, int spacingMm) {
    List<TimberSection> rafters = DATA.get().pitchedRafters();
    double max = rafters.get(rafters.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  public static TimberSection selectWallStud(
      double widthM, double lengthM, double heightM, int spacingMm) {
    UkSpanTableData current = DATA.get();
    UkSpanTableData.WallStuds studs = current.wallStuds();
    UkSpanTableData.StudLimits limits = current.studLimits();
    double maxSide = Math.max(widthM, lengthM);
    double area = widthM * lengthM;
    if (spacingMm <= STANDARD_SPACING_M) {
      if (limits.smallStandard().fits(maxSide, area, heightM)) {
        return studs.stud2x2();
      }
      return limits.mediumStandard().fits(maxSide, area, heightM)
          ? studs.stud2x3()
          : studs.stud2x4();
    }
    return limits.mediumWide().fits(maxSide, area, heightM) ? studs.stud2x3() : studs.stud2x4();
  }

  public static double roundToStockLength(double lengthM) {
    List<Double> stockLengths = DATA.get().stockLengthsM();
    for (double stock : stockLengths) {
      if (lengthM <= stock + SPAN_EPSILON) {
        return stock;
      }
    }
    double maxStock = stockLengths.get(stockLengths.size() - 1);
    return Math.ceil(Math.max(lengthM, maxStock) * 10.0) / 10.0;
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
