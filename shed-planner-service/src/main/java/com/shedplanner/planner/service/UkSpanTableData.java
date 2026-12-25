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

  int[] stockLengthsMm() {
    int[] mm = new int[stockLengthsM.size()];
    for (int i = 0; i < stockLengthsM.size(); i++) {
      mm[i] = (int) Math.round(stockLengthsM.get(i) * 1000.0);
    }
    return mm;
  }

  int maxStockLengthMm() {
    return (int) Math.round(stockLengthsM.get(stockLengthsM.size() - 1) * 1000.0);
  }

  private static <T> List<T> requireNonEmpty(List<T> items, String field) {
    if (items == null || items.isEmpty()) {
      throw new IllegalStateException("UK span table field must not be empty: " + field);
    }
    return List.copyOf(items);
  }

  record WallStuds(TimberSection stud2x2, TimberSection stud2x3, TimberSection stud2x4) {}

  record StudLimit(double maxSide, double maxArea, double maxHeight) {
    boolean fits(double side, double area, double height) {
      return side <= maxSide + SPAN_EPSILON
          && area <= maxArea + SPAN_EPSILON
          && height <= maxHeight + SPAN_EPSILON;
    }
  }

  record StudLimits(StudLimit smallStandard, StudLimit mediumStandard, StudLimit mediumWide) {}
}
