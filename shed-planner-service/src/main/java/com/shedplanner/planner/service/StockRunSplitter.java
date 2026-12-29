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

  /**
   * Splits a continuous timber run length into pieces that fit within standard UK stock lengths.
   *
   * <p>Used for long rim joists, bearer beams, wall plates, ridge boards, and collar ties that
   * exceed a single stock bar.
   *
   * <p>Returns an empty list for non-positive lengths or a single-element list if {@code totalRunMm
   * <= maxStockMm}; otherwise peels off full {@code maxStockMm} lengths while more than {@code 2 *
   * maxStockMm} remains and delegates the final two-piece remainder to {@link
   * #splitIntoTwoStockPieces(int)}.
   *
   * @param totalRunMm total continuous run length in millimeters
   * @return list of individual cut piece lengths in millimeters summing to {@code totalRunMm}
   */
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

  /**
   * Formats a list of cut piece lengths into a concise human-readable summary string.
   *
   * <p>Used in cutting lists and stage instructions to summarize spliced timber runs.
   *
   * <p>Returns {@code "0mm"} when empty or {@code "<len>mm"} for a single piece; otherwise groups
   * identical lengths in insertion order with a {@link LinkedHashMap} and joins entries as {@code
   * "<count>x<len>mm"} or {@code "<len>mm"} separated by {@code " + "}.
   *
   * @param pieces ordered list of cut lengths in millimeters
   * @return formatted piece summary string
   */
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

  /**
   * Splits a remaining run length (&lt;= 2x max stock) into two balanced pieces minimizing stock
   * waste.
   *
   * <p>Called by {@link #splitRunToStock(int)} for the tail of a multi-bar run.
   *
   * <p>Searches all pairs of available UK stock lengths {@code (s1, s2)} with {@code s2 >= s1} and
   * {@code s1 + s2 >= remaining} to minimize total offcut waste {@code (s1 + s2 - remaining)} and
   * secondarily length imbalance {@code (s2 - s1)}, then splits {@code remaining} near half while
   * keeping each piece within {@code bestS1} and {@code bestS2}.
   *
   * @param remaining remaining run length in millimeters (at most twice the longest stock bar)
   * @return two-element immutable list of cut lengths summing to {@code remaining}
   */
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

  /**
   * Allocates as many noggins as possible out of leftover offcut space on already-opened stock
   * bars.
   *
   * <p>Called by {@link TimberStockOptimizer} before buying additional bars solely for noggins.
   *
   * <p>Computes the per-noggin consumption {@code nogginLenMm + kerfMm} and iterates existing
   * {@code bars}, taking up to {@code min(bar.remainingMm / unit, needed - harvested)} noggins per
   * bar until all needed noggins are satisfied or bars are exhausted.
   *
   * @param bars existing opened stock bars from primary framing cuts
   * @param needed total number of noggins required
   * @param nogginLenMm length of each noggin in millimeters
   * @param kerfMm saw blade kerf allowance per cut in millimeters
   * @return number of noggins harvested from existing bar offcuts
   */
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

  /**
   * Opens new stock bars to supply any remaining noggins not harvested from primary offcuts.
   *
   * <p>Called by {@link TimberStockOptimizer} when {@link #harvestNoggins(List, int, int, int)}
   * leaves a positive remainder.
   *
   * <p>Greedily loops while noggins remain, evaluating each candidate UK stock length by how many
   * {@code nogginLenMm + kerfMm} units fit and choosing the stock length with the lowest waste
   * ratio, appending a new {@link TimberStockOptimizer.StockBar} per iteration.
   *
   * @param bars mutable list of opened stock bars to append new noggin bars into
   * @param remaining number of noggins still needed
   * @param nogginLenMm length of each noggin in millimeters
   * @param kerfMm saw blade kerf allowance per cut in millimeters
   */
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
