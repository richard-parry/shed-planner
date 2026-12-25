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

    static StockBar openedWithCut(int stockLengthMm, int usedMm) {
      StockBar bar = new StockBar(stockLengthMm);
      bar.primaryCutsMm.add(usedMm);
      bar.remainingMm = Math.max(0, stockLengthMm - usedMm);
      return bar;
    }

    static StockBar openedWithNoggins(int stockLengthMm, int count, int nogginLenMm, int kerfMm) {
      StockBar bar = new StockBar(stockLengthMm);
      bar.nogginCount = count;
      bar.nogginLengthMm = nogginLenMm;
      bar.remainingMm = Math.max(0, stockLengthMm - count * (nogginLenMm + kerfMm));
      return bar;
    }

    void placeAdditionalCut(int cutMm) {
      primaryCutsMm.add(cutMm);
      remainingMm = Math.max(0, remainingMm - cutMm - SAW_KERF_MM);
    }

    void addNoggins(int count, int nogginLenMm, int kerfMm) {
      nogginCount += count;
      nogginLengthMm = nogginLenMm;
      remainingMm = Math.max(0, remainingMm - count * (nogginLenMm + kerfMm));
    }
  }
}
