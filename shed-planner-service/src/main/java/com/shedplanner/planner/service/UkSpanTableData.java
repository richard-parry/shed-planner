package com.shedplanner.planner.service;

import com.shedplanner.planner.service.UkSpanTables.TimberSection;
import java.util.List;

/** Immutable representation of {@code lookups/uk-span-tables.yml}. */
record UkSpanTableData(
    WallStuds wallStuds,
    List<TimberSection> floorJoists,
    List<TimberSection> flatRoofJoists,
    List<TimberSection> pitchedRafters,
    StudLimits studLimits,
    List<Double> stockLengthsM) {

  private static final double SPAN_EPSILON = 1e-6;

  UkSpanTableData {
    floorJoists = requireNonEmpty(floorJoists, "floorJoists");
    flatRoofJoists = requireNonEmpty(flatRoofJoists, "flatRoofJoists");
    pitchedRafters = requireNonEmpty(pitchedRafters, "pitchedRafters");
    stockLengthsM = requireNonEmpty(stockLengthsM, "stockLengthsM");
  }

  /**
   * Converts the configured standard stock lengths from metres into integer millimetres.
   *
   * <p>Used by timber stock optimizers and run splitters that perform integer millimetre bin
   * packing. Iterates {@code stockLengthsM} in ascending order and rounds each value multiplied by
   * {@code 1000.0}.
   *
   * @return array of standard stock lengths in millimetres matching {@code stockLengthsM} order
   */
  int[] stockLengthsMm() {
    int[] mm = new int[stockLengthsM.size()];
    for (int i = 0; i < stockLengthsM.size(); i++) {
      mm[i] = (int) Math.round(stockLengthsM.get(i) * 1000.0);
    }
    return mm;
  }

  /**
   * Returns the longest standard stock length available in millimetres.
   *
   * <p>Used as the single-bar upper bound when deciding whether a cut requires a custom length or a
   * run must be split. Reads the final element of {@code stockLengthsM} (validated non-empty on
   * construction) and rounds {@code metres * 1000.0}.
   *
   * @return maximum standard stock length in millimetres
   */
  int maxStockLengthMm() {
    return (int) Math.round(stockLengthsM.get(stockLengthsM.size() - 1) * 1000.0);
  }

  /**
   * Validates that a lookup list from YAML is non-null and non-empty and returns an immutable copy.
   *
   * <p>Invoked by the compact constructor of {@code UkSpanTableData} to fail fast on malformed
   * span-table configuration files. Copies items using {@code List.copyOf}.
   *
   * @param <T> element type of the span table list
   * @param items candidate list deserialized from YAML
   * @param field field name included in the error message if empty
   * @return unmodifiable defensive copy of {@code items}
   * @throws IllegalStateException if {@code items} is {@code null} or empty
   */
  private static <T> List<T> requireNonEmpty(List<T> items, String field) {
    if (items == null || items.isEmpty()) {
      throw new IllegalStateException("UK span table field must not be empty: " + field);
    }
    return List.copyOf(items);
  }

  record WallStuds(TimberSection stud2x2, TimberSection stud2x3, TimberSection stud2x4) {}

  record StudLimit(double maxSide, double maxArea, double maxHeight) {
    /**
     * Tests whether a shed's longest side, footprint area, and wall height all fall within this
     * stud tier's limits.
     *
     * <p>Used by {@code UkSpanTables.selectWallStud} when choosing between 2x2, 2x3, and 2x4 wall
     * studs. Compares each dimension against {@code maxSide}, {@code maxArea}, and {@code
     * maxHeight} with {@link #SPAN_EPSILON} tolerance for floating-point representation.
     *
     * @param side longest shed horizontal dimension in metres
     * @param area shed footprint area in square metres
     * @param height shed wall height in metres
     * @return {@code true} if all three dimensions are within the tier's limits
     */
    boolean fits(double side, double area, double height) {
      return side <= maxSide + SPAN_EPSILON
          && area <= maxArea + SPAN_EPSILON
          && height <= maxHeight + SPAN_EPSILON;
    }
  }

  record StudLimits(StudLimit smallStandard, StudLimit mediumStandard, StudLimit mediumWide) {}
}
