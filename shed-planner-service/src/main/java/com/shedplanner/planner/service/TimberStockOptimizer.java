package com.shedplanner.planner.service;

import com.shedplanner.planner.service.ShedCalculationResult.StockBarPattern;
import com.shedplanner.planner.service.ShedCalculationResult.StockLengthAllocation;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Packs timber framing cuts into UK standard stock lengths ({@code 2.4m}–{@code 4.8m}), harvesting
 * offcuts for noggins before ordering extra stock lengths.
 */
final class TimberStockOptimizer {

  static final int SPECIAL_STEP_MM = 600;
  static final int SAW_KERF_MM = 3;

  private TimberStockOptimizer() {}

  /**
   * Optimizes a bill of primary timber cuts and noggin blocks into UK standard stock lengths.
   *
   * <p>Used during framing material estimation to minimize waste by packing primary structural cuts
   * into standard stock bars, harvesting leftover offcuts for noggins via {@link
   * StockRunSplitter#harvestNoggins}, and ordering additional bars only for any remaining noggins.
   * If no positive primary cuts or noggins are required, returns an empty {@code TimberFramePlan}.
   *
   * @param timberLabel display label describing the timber section (e.g., stud or joist size)
   * @param primaryCutsMm list of required primary cut lengths in millimetres
   * @param requiredNoggins number of noggin blocks needed (clamped to {@code >= 0})
   * @param nogginLengthMm length of each noggin block in millimetres (zeroed if no noggins needed)
   * @return summarized {@code TimberFramePlan} containing stock allocations, cut totals, and bar
   *     cutting patterns
   */
  static TimberFramePlan optimizeTimber(
      String timberLabel, List<Integer> primaryCutsMm, int requiredNoggins, int nogginLengthMm) {
    int safeNogginCount = Math.max(0, requiredNoggins);
    int safeNogginLen = safeNogginCount > 0 ? Math.max(0, nogginLengthMm) : 0;
    List<Integer> sortedCuts = filterAndSortCuts(primaryCutsMm);
    if (sortedCuts.isEmpty() && safeNogginCount == 0) {
      return new TimberFramePlan(
          timberLabel, List.of(), 0, 0.0, 0.0, 0, 0, 0, safeNogginLen, 0.0, 0.0, 0.0, List.of());
    }

    List<StockBar> bars = packPrimaryCuts(sortedCuts, safeNogginCount, safeNogginLen);
    int nogginsFromOffcuts =
        StockRunSplitter.harvestNoggins(bars, safeNogginCount, safeNogginLen, SAW_KERF_MM);
    int nogginsFromNewStock = Math.max(0, safeNogginCount - nogginsFromOffcuts);
    if (nogginsFromNewStock > 0 && safeNogginLen > 0) {
      StockRunSplitter.packRemainingNoggins(bars, nogginsFromNewStock, safeNogginLen, SAW_KERF_MM);
    }

    return summarizePlan(
        timberLabel,
        bars,
        sortedCuts,
        safeNogginCount,
        nogginsFromOffcuts,
        nogginsFromNewStock,
        safeNogginLen);
  }

  /**
   * Filters out non-positive cut lengths and sorts the remaining cuts in descending order.
   *
   * <p>Prepares input lengths for first-fit / best-fit decreasing bin packing so the longest cuts
   * open bars first and smaller cuts fill leftover space efficiently. Returns an empty list if the
   * input is {@code null} or contains no positive values.
   *
   * @param primaryCutsMm raw list of requested cut lengths in millimetres, possibly {@code null}
   * @return mutable list of positive cut lengths sorted from longest to shortest
   */
  private static List<Integer> filterAndSortCuts(List<Integer> primaryCutsMm) {
    List<Integer> sorted = new ArrayList<>();
    if (primaryCutsMm != null) {
      for (int cut : primaryCutsMm) {
        if (cut > 0) {
          sorted.add(cut);
        }
      }
    }
    sorted.sort(Comparator.reverseOrder());
    return sorted;
  }

  /**
   * Packs descending primary cuts into stock bars using best-fit decreasing selection and
   * waste-minimizing bar opening.
   *
   * <p>Cuts exceeding the maximum standard stock length from {@code UkSpanTables} are allocated to
   * dedicated custom bars rounded up to the next {@link #SPECIAL_STEP_MM} (600mm) multiple. Normal
   * cuts are placed into the existing bar leaving the least remaining space after accounting for
   * {@link #SAW_KERF_MM}, or open a new bar whose stock length minimizes simulated waste ratio when
   * factoring in upcoming cuts and unallocated noggins.
   *
   * @param sortedCuts positive primary cuts sorted in descending order
   * @param requiredNoggins total number of noggins required across the plan
   * @param nogginLenMm length of each noggin in millimetres
   * @return list of opened {@code StockBar} instances populated with all primary cuts
   */
  private static List<StockBar> packPrimaryCuts(
      List<Integer> sortedCuts, int requiredNoggins, int nogginLenMm) {
    int maxStockMm = UkSpanTables.current().maxStockLengthMm();
    List<StockBar> bars = new ArrayList<>();
    for (int i = 0; i < sortedCuts.size(); i++) {
      int cut = sortedCuts.get(i);
      if (cut > maxStockMm) {
        int specialLen = (cut + SPECIAL_STEP_MM - 1) / SPECIAL_STEP_MM * SPECIAL_STEP_MM;
        bars.add(StockBar.openedWithCut(specialLen, cut));
        continue;
      }
      StockBar bestFit = findBestFitBar(bars, cut);
      if (bestFit != null) {
        bestFit.placeAdditionalCut(cut);
        continue;
      }
      int unallocated = countUnallocatedNoggins(bars, requiredNoggins, nogginLenMm);
      bars.add(
          StockBar.openedWithCut(
              chooseOptimalStockLength(sortedCuts, i, unallocated, nogginLenMm), cut));
    }
    return bars;
  }

  /**
   * Calculates how many required noggins cannot yet be cut from remaining offcuts on existing bars.
   *
   * <p>Called before opening a new stock bar so the stock-length selector knows whether leftover
   * offcut capacity on the new bar can still absorb outstanding noggins. Divides each bar's
   * remaining length by {@code nogginLenMm + SAW_KERF_MM} and subtracts the covered total from
   * {@code requiredNoggins}.
   *
   * @param bars currently opened stock bars
   * @param requiredNoggins total noggins required by the framing run
   * @param nogginLenMm length of each noggin in millimetres
   * @return remaining unallocated noggin count, or {@code 0} when already covered or invalid inputs
   */
  private static int countUnallocatedNoggins(
      List<StockBar> bars, int requiredNoggins, int nogginLenMm) {
    if (requiredNoggins <= 0 || nogginLenMm <= 0) {
      return 0;
    }
    int unit = nogginLenMm + SAW_KERF_MM;
    int covered = 0;
    for (StockBar bar : bars) {
      covered += bar.remainingMm / unit;
      if (covered >= requiredNoggins) {
        return 0;
      }
    }
    return requiredNoggins - covered;
  }

  /**
   * Finds the existing bar whose remaining length most tightly accommodates a given cut plus saw
   * kerf.
   *
   * <p>Implements the best-fit rule during primary cut packing to preserve larger offcuts on other
   * bars for longer cuts or multi-noggin harvesting. Scans all opened bars for {@code remainingMm
   * >= cut + SAW_KERF_MM} and picks the bar with the smallest post-cut remainder.
   *
   * @param bars currently opened stock bars
   * @param cut cut length in millimetres to place
   * @return best-fitting {@code StockBar}, or {@code null} if no existing bar can fit the cut
   */
  private static StockBar findBestFitBar(List<StockBar> bars, int cut) {
    StockBar best = null;
    int bestRemaining = Integer.MAX_VALUE;
    int needed = cut + SAW_KERF_MM;
    for (StockBar bar : bars) {
      if (bar.remainingMm >= needed && bar.remainingMm - needed < bestRemaining) {
        bestRemaining = bar.remainingMm - needed;
        best = bar;
      }
    }
    return best;
  }

  /**
   * Selects the standard UK stock length that minimizes simulated offcut waste when opening a new
   * bar.
   *
   * <p>Evaluates every standard length from {@code UkSpanTables.current().stockLengthsMm()} that is
   * at least as long as the current cut, calling {@link #simulateRemainingMm} to estimate leftover
   * waste after greedily packing subsequent cuts and unallocated noggins. Prefers the candidate
   * with the lowest waste-to-length ratio (using a {@code 1e-6} tie-breaking tolerance).
   *
   * @param sortedCuts descending list of primary cuts
   * @param currentIndex index of the cut that triggered opening a new bar
   * @param requiredNoggins remaining unallocated noggins to consider during simulation
   * @param nogginLenMm length of each noggin in millimetres
   * @return optimal standard stock length in millimetres
   */
  private static int chooseOptimalStockLength(
      List<Integer> sortedCuts, int currentIndex, int requiredNoggins, int nogginLenMm) {
    int[] stockLengths = UkSpanTables.current().stockLengthsMm();
    int maxStockMm = stockLengths[stockLengths.length - 1];
    int cut = sortedCuts.get(currentIndex);
    int bestStock = maxStockMm;
    double bestWasteRatio = Double.MAX_VALUE;
    for (int candidate : stockLengths) {
      if (candidate < cut) {
        continue;
      }
      int rem =
          simulateRemainingMm(
              candidate, sortedCuts, currentIndex, requiredNoggins, nogginLenMm, maxStockMm);
      double ratio = rem / (double) candidate;
      if (ratio < bestWasteRatio - 1e-6) {
        bestWasteRatio = ratio;
        bestStock = candidate;
      }
    }
    return bestStock;
  }

  /**
   * Simulates remaining waste on a candidate stock bar after placing the triggering cut, subsequent
   * fitting primary cuts, and as many unallocated noggins as fit.
   *
   * <p>Used by {@link #chooseOptimalStockLength} to score each standard stock length without
   * mutating the live bar list. Deducts the initial cut immediately, then iterates forward through
   * remaining cuts within {@code maxStockMm} subtracting {@code next + SAW_KERF_MM} when they fit,
   * and finally deducts whole {@code nogginLenMm + SAW_KERF_MM} units up to {@code
   * requiredNoggins}.
   *
   * @param candidate candidate stock bar length in millimetres
   * @param sortedCuts descending list of all primary cuts
   * @param idx index of the initial cut placed in the candidate bar
   * @param requiredNoggins count of noggins still needing offcut space
   * @param nogginLenMm length of a single noggin in millimetres
   * @param maxStockMm maximum standard stock length in millimetres
   * @return simulated unallocated remainder in millimetres
   */
  private static int simulateRemainingMm(
      int candidate,
      List<Integer> sortedCuts,
      int idx,
      int requiredNoggins,
      int nogginLenMm,
      int maxStockMm) {
    int rem = candidate - sortedCuts.get(idx);
    for (int j = idx + 1; j < sortedCuts.size(); j++) {
      int next = sortedCuts.get(j);
      if (next <= maxStockMm && rem >= next + SAW_KERF_MM) {
        rem -= next + SAW_KERF_MM;
      }
    }
    if (requiredNoggins > 0 && nogginLenMm > 0) {
      int unit = nogginLenMm + SAW_KERF_MM;
      rem -= Math.min(requiredNoggins, rem / unit) * unit;
    }
    return rem;
  }

  /**
   * Aggregates packed stock bars into a complete {@code TimberFramePlan} summary with purchase
   * totals, offcut yield, and waste metrics.
   *
   * <p>Counts bars per stock length in ascending order via a {@code TreeMap}, computes total
   * purchased metres, net cut metres (primary cuts plus all noggins), waste metres and percentage,
   * and groups identical bar layouts via {@link #buildBarPatterns}.
   *
   * @param timberLabel display label of the timber section
   * @param bars final list of packed stock bars including primary cuts and noggins
   * @param primaryCuts filtered list of primary cut lengths in millimetres
   * @param totalNoggins total noggins required
   * @param fromOffcuts count of noggins harvested from primary-cut offcuts
   * @param fromNewStock count of noggins packed onto newly opened bars
   * @param nogginLenMm length of each noggin in millimetres
   * @return immutable {@code TimberFramePlan} summary record
   */
  private static TimberFramePlan summarizePlan(
      String timberLabel,
      List<StockBar> bars,
      List<Integer> primaryCuts,
      int totalNoggins,
      int fromOffcuts,
      int fromNewStock,
      int nogginLenMm) {
    Map<Integer, Integer> counts = new TreeMap<>();
    long totalPurchasedMm = 0;
    for (StockBar bar : bars) {
      counts.merge(bar.stockLengthMm, 1, Integer::sum);
      totalPurchasedMm += bar.stockLengthMm;
    }
    List<StockLengthAllocation> allocations = new ArrayList<>();
    for (Map.Entry<Integer, Integer> entry : counts.entrySet()) {
      allocations.add(new StockLengthAllocation(entry.getKey(), entry.getValue()));
    }
    long primaryCutMm = 0;
    for (int cut : primaryCuts) {
      primaryCutMm += cut;
    }
    double purchasedExactM = totalPurchasedMm / 1000.0;
    double totalCutM = (primaryCutMm + (long) totalNoggins * nogginLenMm) / 1000.0;
    double wasteM = Math.max(0.0, purchasedExactM - totalCutM);
    double wastePct = purchasedExactM > 0 ? wasteM / purchasedExactM * 100.0 : 0.0;
    List<StockBarPattern> barPatterns = buildBarPatterns(bars);
    return new TimberFramePlan(
        timberLabel,
        allocations,
        (int) Math.ceil(purchasedExactM),
        purchasedExactM,
        totalCutM,
        totalNoggins,
        fromOffcuts,
        fromNewStock,
        nogginLenMm,
        (long) fromOffcuts * nogginLenMm / 1000.0,
        wasteM,
        wastePct,
        barPatterns);
  }

  /**
   * Groups individual stock bars that share identical stock length, cut lists, and noggin counts
   * into summarized cutting patterns.
   *
   * <p>Used to render concise cutting lists showing how many times each bar pattern must be cut and
   * its per-bar waste millimetres and percentage (rounded to one decimal place).
   *
   * @param bars packed stock bars to group
   * @return unmodifiable list of {@code StockBarPattern} entries preserving discovery order
   */
  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  private static List<StockBarPattern> buildBarPatterns(List<StockBar> bars) {
    Map<BarPatternKey, Integer> grouped = new LinkedHashMap<>();
    for (StockBar bar : bars) {
      BarPatternKey key =
          new BarPatternKey(
              bar.stockLengthMm,
              List.copyOf(bar.primaryCutsMm),
              bar.nogginCount,
              bar.nogginLengthMm);
      grouped.merge(key, 1, Integer::sum);
    }
    List<StockBarPattern> patterns = new ArrayList<>(grouped.size());
    for (Map.Entry<BarPatternKey, Integer> entry : grouped.entrySet()) {
      BarPatternKey key = entry.getKey();
      long usedCutMm = 0;
      for (int cut : key.primaryCutsMm()) {
        usedCutMm += cut;
      }
      usedCutMm += (long) key.nogginCount() * key.nogginLengthMm();
      int wasteMm = (int) Math.max(0L, key.stockLengthMm() - usedCutMm);
      double wastePct =
          key.stockLengthMm() > 0 ? Math.round(wasteMm * 1000.0 / key.stockLengthMm()) / 10.0 : 0.0;
      patterns.add(
          new StockBarPattern(
              key.stockLengthMm(),
              entry.getValue(),
              key.primaryCutsMm(),
              key.nogginCount(),
              key.nogginLengthMm(),
              wasteMm,
              wastePct));
    }
    return List.copyOf(patterns);
  }

  private record BarPatternKey(
      int stockLengthMm, List<Integer> primaryCutsMm, int nogginCount, int nogginLengthMm) {}

  static final class StockBar {
    final int stockLengthMm;
    final List<Integer> primaryCutsMm = new ArrayList<>();
    int nogginCount;
    int nogginLengthMm;
    int remainingMm;

    StockBar(int stockLengthMm) {
      this.stockLengthMm = stockLengthMm;
      this.remainingMm = stockLengthMm;
    }

    /**
     * Creates a new {@code StockBar} pre-loaded with its initial primary cut.
     *
     * <p>Used when opening a fresh stock bar for a primary cut that did not fit into existing bars;
     * records {@code usedMm} in {@code primaryCutsMm} and initializes {@code remainingMm} to {@code
     * Math.max(0, stockLengthMm - usedMm)}.
     *
     * @param stockLengthMm total length of the stock bar in millimetres
     * @param usedMm initial primary cut length in millimetres
     * @return newly created {@code StockBar} containing the initial cut
     */
    static StockBar openedWithCut(int stockLengthMm, int usedMm) {
      StockBar bar = new StockBar(stockLengthMm);
      bar.primaryCutsMm.add(usedMm);
      bar.remainingMm = Math.max(0, stockLengthMm - usedMm);
      return bar;
    }

    /**
     * Creates a new {@code StockBar} dedicated to noggin cuts.
     *
     * <p>Used when offcuts from primary bars cannot supply all required noggins; sets {@code
     * nogginCount} and {@code nogginLengthMm} and subtracts {@code count * (nogginLenMm + kerfMm)}
     * from {@code stockLengthMm} (clamped at zero).
     *
     * @param stockLengthMm total length of the stock bar in millimetres
     * @param count number of noggins placed on the bar
     * @param nogginLenMm length of each noggin in millimetres
     * @param kerfMm saw kerf allowance per cut in millimetres
     * @return newly created {@code StockBar} allocated to noggins
     */
    static StockBar openedWithNoggins(int stockLengthMm, int count, int nogginLenMm, int kerfMm) {
      StockBar bar = new StockBar(stockLengthMm);
      bar.nogginCount = count;
      bar.nogginLengthMm = nogginLenMm;
      bar.remainingMm = Math.max(0, stockLengthMm - count * (nogginLenMm + kerfMm));
      return bar;
    }

    /**
     * Appends an additional primary cut to this bar and deducts the cut plus saw kerf from
     * remaining length.
     *
     * <p>Used by best-fit primary cut packing when an existing bar has sufficient remainder; clamps
     * {@code remainingMm} to zero to guard against negative rounding.
     *
     * @param cutMm length of the additional primary cut in millimetres
     */
    void placeAdditionalCut(int cutMm) {
      primaryCutsMm.add(cutMm);
      remainingMm = Math.max(0, remainingMm - cutMm - SAW_KERF_MM);
    }

    /**
     * Records additional noggins harvested from or packed onto this bar and reduces remaining
     * length.
     *
     * <p>Increments {@code nogginCount}, updates {@code nogginLengthMm}, and deducts {@code count *
     * (nogginLenMm + kerfMm)} from {@code remainingMm} (clamped at zero).
     *
     * @param count number of noggins added to this bar
     * @param nogginLenMm length of each noggin in millimetres
     * @param kerfMm saw kerf allowance per cut in millimetres
     */
    void addNoggins(int count, int nogginLenMm, int kerfMm) {
      nogginCount += count;
      nogginLengthMm = nogginLenMm;
      remainingMm = Math.max(0, remainingMm - count * (nogginLenMm + kerfMm));
    }
  }
}
