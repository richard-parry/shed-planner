package com.shedplanner.planner.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Splits continuous timber runs across UK standard stock lengths and formats piece summaries. */
final class StockRunSplitter {

  private static final int SINGLE_ITEM_COUNT = 1;
  private static final String MILLIMETRE_UNIT = "mm";

  private StockRunSplitter() {}

  static List<Integer> splitRunToStock(int totalRunMm) {
    if (totalRunMm <= 0) {
      return List.of();
    }
    int maxStockMm = UkSpanTables.current().maxStockLengthMm();
    if (totalRunMm <= maxStockMm) {
      return List.of(totalRunMm);
    }
    List<Integer> pieces = new ArrayList<>();
    int remaining = totalRunMm;
    while (remaining > maxStockMm * 2) {
      pieces.add(maxStockMm);
      remaining -= maxStockMm;
    }
    pieces.addAll(splitIntoTwoStockPieces(remaining));
    return pieces;
  }

  static String formatRunPieces(List<Integer> pieces) {
    if (pieces.isEmpty()) {
      return "0mm";
    }
    if (pieces.size() == SINGLE_ITEM_COUNT) {
      return pieces.get(0) + MILLIMETRE_UNIT;
    }
    Map<Integer, Integer> grouped = new LinkedHashMap<>();
    for (int piece : pieces) {
      grouped.merge(piece, SINGLE_ITEM_COUNT, Integer::sum);
    }
    List<String> parts = new ArrayList<>();
    for (Map.Entry<Integer, Integer> entry : grouped.entrySet()) {
      parts.add(
          entry.getValue() == SINGLE_ITEM_COUNT
              ? entry.getKey() + MILLIMETRE_UNIT
              : entry.getValue() + "x" + entry.getKey() + MILLIMETRE_UNIT);
    }
    return String.join(" + ", parts);
  }

  private static List<Integer> splitIntoTwoStockPieces(int remaining) {
    int[] stockLengths = UkSpanTables.current().stockLengthsMm();
    int maxStockMm = stockLengths[stockLengths.length - 1];
    int bestS1 = maxStockMm;
    int bestS2 = maxStockMm;
    int bestWaste = Integer.MAX_VALUE;
    int bestDiff = Integer.MAX_VALUE;
    for (int s1 : stockLengths) {
      for (int s2 : stockLengths) {
        if (s2 < s1 || s1 + s2 < remaining) {
          continue;
        }
        int waste = s1 + s2 - remaining;
        int diff = s2 - s1;
        if (waste < bestWaste || waste == bestWaste && diff < bestDiff) {
          bestWaste = waste;
          bestDiff = diff;
          bestS1 = s1;
          bestS2 = s2;
        }
      }
    }
    int cut1 = Math.min(bestS1, (remaining + 1) / 2);
    if (remaining - cut1 > bestS2) {
      cut1 = remaining - bestS2;
    }
    return List.of(cut1, remaining - cut1);
  }

  static int harvestNoggins(
      List<TimberStockOptimizer.StockBar> bars, int needed, int nogginLenMm, int kerfMm) {
    if (needed <= 0 || nogginLenMm <= 0) {
      return 0;
    }
    int unit = nogginLenMm + kerfMm;
    int harvested = 0;
    for (TimberStockOptimizer.StockBar bar : bars) {
      int take = Math.min(bar.remainingMm / unit, needed - harvested);
      if (take > 0) {
        bar.addNoggins(take, nogginLenMm, kerfMm);
        harvested += take;
        if (harvested >= needed) {
          break;
        }
      }
    }
    return harvested;
  }

  static void packRemainingNoggins(
      List<TimberStockOptimizer.StockBar> bars, int remaining, int nogginLenMm, int kerfMm) {
    int[] stockLengths = UkSpanTables.current().stockLengthsMm();
    int unit = nogginLenMm + kerfMm;
    int left = remaining;
    while (left > 0) {
      int bestStock = stockLengths[0];
      double bestWasteRatio = Double.MAX_VALUE;
      int bestTake = 1;
      for (int candidate : stockLengths) {
        int capacity = candidate / unit;
        if (capacity <= 0) {
          continue;
        }
        int take = Math.min(left, capacity);
        double ratio = (candidate - take * unit) / (double) candidate;
        if (ratio < bestWasteRatio - 1e-6) {
          bestWasteRatio = ratio;
          bestStock = candidate;
          bestTake = take;
        }
      }
      bars.add(
          TimberStockOptimizer.StockBar.openedWithNoggins(
              bestStock, bestTake, nogginLenMm, kerfMm));
      left -= bestTake;
    }
  }
}
