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

  /**
   * Returns the active immutable UK span-table dataset loaded from YAML.
   *
   * <p>Provides package-internal access to stock lengths and stud limits via the atomic {@link
   * #DATA} reference.
   *
   * @return current {@code UkSpanTableData} instance
   */
  static UkSpanTableData current() {
    return DATA.get();
  }

  /**
   * Selects the lightest C24 floor joist section capable of spanning the given clear span at the
   * requested centre spacing.
   *
   * <p>Delegates to {@code TimberSection.selectFrom} over {@code DATA.get().floorJoists()}, falling
   * back to the deepest section if the span exceeds all table entries.
   *
   * @param clearSpanM clear unsupported joist span in metres
   * @param spacingMm joist centre-to-centre spacing in millimetres (400mm or 600mm lookup)
   * @return selected {@code TimberSection} for floor joists
   */
  public static TimberSection selectFloorJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().floorJoists(), clearSpanM, spacingMm);
  }

  /**
   * Selects the lightest C24 flat-roof joist section capable of spanning the given clear span at
   * the requested centre spacing.
   *
   * <p>Delegates to {@code TimberSection.selectFrom} over {@code DATA.get().flatRoofJoists()},
   * returning the largest listed section when {@code clearSpanM} exceeds single-span limits.
   *
   * @param clearSpanM clear unsupported roof joist span in metres
   * @param spacingMm joist centre-to-centre spacing in millimetres
   * @return selected {@code TimberSection} for flat-roof joists
   */
  public static TimberSection selectFlatRoofJoist(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().flatRoofJoists(), clearSpanM, spacingMm);
  }

  /**
   * Selects the lightest C24 pitched-roof rafter section capable of spanning the given horizontal
   * clear span at the requested spacing.
   *
   * <p>Delegates to {@code TimberSection.selectFrom} over {@code DATA.get().pitchedRafters()},
   * falling back to the deepest listed rafter when the span exceeds single-span limits.
   *
   * @param clearSpanM clear rafter span in metres
   * @param spacingMm rafter centre-to-centre spacing in millimetres
   * @return selected {@code TimberSection} for pitched-roof rafters
   */
  public static TimberSection selectPitchedRoofRafter(double clearSpanM, int spacingMm) {
    return TimberSection.selectFrom(DATA.get().pitchedRafters(), clearSpanM, spacingMm);
  }

  /**
   * Returns the maximum supported clear floor joist span across all tabulated sections for the
   * given spacing.
   *
   * <p>Reads the final (deepest) entry in {@code DATA.get().floorJoists()} and queries {@code
   * maxSpanForSpacing(spacingMm)}.
   *
   * @param spacingMm joist centre-to-centre spacing in millimetres
   * @return maximum clear floor span in metres
   */
  public static double maxFloorSpan(int spacingMm) {
    List<TimberSection> joists = DATA.get().floorJoists();
    return joists.get(joists.size() - 1).maxSpanForSpacing(spacingMm);
  }

  /**
   * Returns the maximum clear span permitted for the smallest tabulated floor joist (2x4) at the
   * given spacing.
   *
   * <p>Reads the first entry of {@code DATA.get().floorJoists()} and evaluates {@code
   * maxSpanForSpacing(spacingMm)}, used to check when deeper joists or intermediate bearer lines
   * are warranted.
   *
   * @param spacingMm joist centre-to-centre spacing in millimetres
   * @return maximum clear span in metres for the baseline floor joist section
   */
  public static double max2x4FloorSpan(int spacingMm) {
    return DATA.get().floorJoists().get(0).maxSpanForSpacing(spacingMm);
  }

  /**
   * Determines whether a flat-roof clear span exceeds the maximum single-span capacity of all
   * tabulated flat-roof joists.
   *
   * <p>Compares {@code clearSpanM} against the last entry of {@code DATA.get().flatRoofJoists()}
   * plus {@link #SPAN_EPSILON}, indicating when purlins or intermediate supports are required.
   *
   * @param clearSpanM clear flat-roof span in metres
   * @param spacingMm joist centre-to-centre spacing in millimetres
   * @return {@code true} if {@code clearSpanM} exceeds the largest tabulated flat-roof joist span
   */
  public static boolean exceedsFlatRoofSingleSpan(double clearSpanM, int spacingMm) {
    List<TimberSection> joists = DATA.get().flatRoofJoists();
    double max = joists.get(joists.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  /**
   * Determines whether a pitched-roof span exceeds the maximum single-span capacity of all
   * tabulated pitched rafters.
   *
   * <p>Compares {@code clearSpanM} against the last entry of {@code DATA.get().pitchedRafters()}
   * plus {@link #SPAN_EPSILON}, signaling when collar ties or purlins are needed.
   *
   * @param clearSpanM clear pitched-rafter span in metres
   * @param spacingMm rafter centre-to-centre spacing in millimetres
   * @return {@code true} if {@code clearSpanM} exceeds the largest tabulated pitched-rafter span
   */
  public static boolean exceedsPitchedRoofSingleSpan(double clearSpanM, int spacingMm) {
    List<TimberSection> rafters = DATA.get().pitchedRafters();
    double max = rafters.get(rafters.size() - 1).maxSpanForSpacing(spacingMm);
    return clearSpanM > max + SPAN_EPSILON;
  }

  /**
   * Selects an appropriate C24 wall stud section based on shed footprint dimensions, wall height,
   * and stud spacing.
   *
   * <p>Computes {@code maxSide = Math.max(widthM, lengthM)} and footprint {@code area = widthM *
   * lengthM}. For standard spacing ({@code <= 400mm}), tests {@code smallStandard} (returning 2x2)
   * then {@code mediumStandard} (returning 2x3), defaulting to 2x4. For wider spacing ({@code >
   * 400mm}), disallows 2x2 and chooses 2x3 if {@code mediumWide} fits or 2x4 otherwise.
   *
   * @param widthM shed width in metres
   * @param lengthM shed length in metres
   * @param heightM shed eaves/wall height in metres
   * @param spacingMm wall stud centre spacing in millimetres
   * @return recommended {@code TimberSection} for wall framing
   */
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

  /**
   * Rounds a required timber length up to the nearest standard UK stock length, or to the next 0.1m
   * increment above the maximum stock length.
   *
   * <p>Scans {@code DATA.get().stockLengthsM()} in ascending order and returns the first stock
   * length greater than or equal to {@code lengthM - SPAN_EPSILON}. If {@code lengthM} exceeds the
   * largest standard stock length, returns {@code Math.ceil(Math.max(lengthM, maxStock) * 10.0) /
   * 10.0}.
   *
   * @param lengthM required timber piece length in metres
   * @return rounded standard stock length in metres (or 0.1m-stepped custom length)
   */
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

    /**
     * Returns this section's maximum allowable clear span for the given centre spacing.
     *
     * <p>Uses {@code maxSpan400m} when {@code spacingMm <= 400.0} and falls back to {@code
     * maxSpan600m} for wider 600mm spacing.
     *
     * @param spacingMm member centre-to-centre spacing in millimetres
     * @return maximum allowable clear span in metres
     */
    public double maxSpanForSpacing(int spacingMm) {
      return spacingMm <= STANDARD_SPACING_M ? maxSpan400m : maxSpan600m;
    }

    /**
     * Formats a human-readable timber section label combining metric dimensions, imperial nominal
     * size, and C24 grade.
     *
     * <p>Concatenates {@code thicknessMm}, {@code depthMm}, and {@code imperialLabel} into the form
     * {@code "47x100mm (2x4) C24"}.
     *
     * @return formatted display label for BOMs and structural specs
     */
    public String displayLabel() {
      return thicknessMm + "x" + depthMm + "mm (" + imperialLabel + ") C24";
    }

    /**
     * Finds the first section in a sorted span-table list whose span capacity meets or exceeds the
     * requested clear span at the given spacing.
     *
     * <p>Iterates {@code table} from lightest to heaviest section, comparing {@code clearSpanM <=
     * section.maxSpanForSpacing(spacingMm) + SPAN_EPSILON}, and falls back to the last entry if no
     * section is sufficient.
     *
     * @param table ordered list of candidate {@code TimberSection} entries
     * @param clearSpanM required clear span in metres
     * @param spacingMm member centre spacing in millimetres
     * @return first matching {@code TimberSection}, or the heaviest section in {@code table}
     */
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
