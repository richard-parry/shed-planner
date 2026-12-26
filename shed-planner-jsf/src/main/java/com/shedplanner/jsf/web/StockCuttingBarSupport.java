package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.StockCutSegmentDto;
import com.shedplanner.jsf.dto.StockCuttingBarDto;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Builds CSS-proportional view models for visual stock-length timber cutting bars. */
public final class StockCuttingBarSupport {

  private static final double MIN_INLINE_LABEL_PCT = 11.0;
  private static final double MIN_WASTE_INLINE_PCT = 10.0;
  private static final double MAX_WIDTH_PCT = 100.0;

  private StockCuttingBarSupport() {}

  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  static List<CuttingMaterialGroupView> buildGroups(ProjectDetailDto project) {
    if (project == null || project.stockCuttingBars().isEmpty()) {
      return List.of();
    }
    Map<GroupKey, List<StockCuttingBarDto>> grouped = new LinkedHashMap<>();
    for (StockCuttingBarDto bar : project.stockCuttingBars()) {
      GroupKey key = new GroupKey(safeText(bar.stage()), safeText(bar.material()));
      grouped.computeIfAbsent(key, k -> new ArrayList<>()).add(bar);
    }
    List<CuttingMaterialGroupView> result = new ArrayList<>(grouped.size());
    for (Map.Entry<GroupKey, List<StockCuttingBarDto>> entry : grouped.entrySet()) {
      result.add(toGroupView(entry.getKey(), entry.getValue()));
    }
    return List.copyOf(result);
  }

  private static CuttingMaterialGroupView toGroupView(
      GroupKey key, List<StockCuttingBarDto> rawBars) {
    int totalBars = 0;
    long totalStockMm = 0;
    long totalWasteMm = 0;
    List<CuttingBarView> barViews = new ArrayList<>(rawBars.size());
    for (StockCuttingBarDto bar : rawBars) {
      int safeCount = Math.max(1, bar.barCount());
      totalBars += safeCount;
      totalStockMm += (long) bar.stockLengthMm() * safeCount;
      totalWasteMm += (long) Math.max(0, bar.wasteMm()) * safeCount;
      barViews.add(toBarView(bar));
    }
    double avgWastePct = totalStockMm > 0 ? totalWasteMm * 100.0 / totalStockMm : 0.0;
    return new CuttingMaterialGroupView(
        key.stage(),
        key.material(),
        totalBars,
        String.format(Locale.ROOT, "%.1fm total", totalStockMm / 1000.0),
        String.format(Locale.ROOT, "%.1f%% avg offcut", avgWastePct),
        barViews);
  }

  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  private static CuttingBarView toBarView(StockCuttingBarDto bar) {
    int stockLen = Math.max(1, bar.stockLengthMm());
    double remainingPct = MAX_WIDTH_PCT;
    List<BarSegmentView> segments = new ArrayList<>(bar.cuts().size());
    List<String> summaryParts = new ArrayList<>(bar.cuts().size());
    for (StockCutSegmentDto cut : bar.cuts()) {
      double rawPct = cut.lengthMm() * 100.0 / stockLen;
      double clampedPct = Math.max(0.0, Math.min(remainingPct, rawPct));
      remainingPct -= clampedPct;
      String tooltip =
          cut.offcutNoggin()
              ? cut.label() + " (harvested from offcut)"
              : cut.label() + " primary cut";
      segments.add(
          new BarSegmentView(
              cut.label(),
              cut.lengthMm(),
              formatPercent(clampedPct),
              cut.offcutNoggin(),
              clampedPct >= MIN_INLINE_LABEL_PCT,
              tooltip));
      summaryParts.add(cut.offcutNoggin() ? cut.label() + " (offcut)" : cut.label());
    }
    int wasteMm = Math.max(0, bar.wasteMm());
    double wastePct = Math.max(0.0, Math.min(remainingPct, wasteMm * 100.0 / stockLen));
    String wasteLabel = String.format(Locale.ROOT, "%.1f%%", bar.wastePercent());
    String summary =
        (summaryParts.isEmpty() ? "Full bar offcut" : String.join(" + ", summaryParts))
            + String.format(Locale.ROOT, " · Offcut: %dmm (%s)", wasteMm, wasteLabel);
    return new CuttingBarView(
        stockLen,
        String.format(Locale.ROOT, "%.1fm stock", stockLen / 1000.0),
        Math.max(1, bar.barCount()),
        segments,
        wasteMm,
        wasteLabel,
        formatPercent(wastePct),
        wastePct >= MIN_WASTE_INLINE_PCT,
        summary);
  }

  private static String formatPercent(double value) {
    return String.format(Locale.ROOT, "%.2f%%", value);
  }

  private static String safeText(String value) {
    return value == null ? "" : value.trim();
  }

  private record GroupKey(String stage, String material) {}

  public record BarSegmentView(
      String label,
      int lengthMm,
      String widthPercentCss,
      boolean offcutNoggin,
      boolean showInlineLabel,
      String tooltip) {}

  public record CuttingBarView(
      int stockLengthMm,
      String stockLengthLabel,
      int barCount,
      List<BarSegmentView> segments,
      int wasteMm,
      String wastePercentLabel,
      String wasteWidthPercentCss,
      boolean showWasteInlineLabel,
      String cutsSummary) {

    public CuttingBarView {
      segments = segments == null ? List.of() : List.copyOf(segments);
    }
  }

  public record CuttingMaterialGroupView(
      String stage,
      String material,
      int totalBars,
      String totalStockMetersLabel,
      String averageWastePercentLabel,
      List<CuttingBarView> bars) {

    public CuttingMaterialGroupView {
      bars = bars == null ? List.of() : List.copyOf(bars);
    }
  }
}
