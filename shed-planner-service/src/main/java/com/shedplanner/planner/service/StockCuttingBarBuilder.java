package com.shedplanner.planner.service;

import com.shedplanner.planner.dto.StockCutSegmentDto;
import com.shedplanner.planner.dto.StockCuttingBarDto;
import com.shedplanner.planner.service.ShedCalculationResult.StockBarPattern;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.util.ArrayList;
import java.util.List;

/** Converts optimized timber bar patterns into DTOs for visual stock-length nesting bars. */
final class StockCuttingBarBuilder {

  private static final String STAGE_BASE = "Stage 1: Base";
  private static final String STAGE_FLOOR = "Stage 2: Floor";
  private static final String STAGE_WALLS = "Stage 3: Walls";
  private static final String STAGE_ROOF = "Stage 4: Roof";
  private static final String MILLIMETRE_UNIT = "mm";

  private StockCuttingBarBuilder() {}

  /**
   * Converts all structural stage timber plans in a calculation result into visual stock-cutting
   * bar DTOs.
   *
   * <p>Used by the plan response builder to populate cutting-diagram bar charts across base, floor,
   * wall, and roof stages.
   *
   * <p>Appends bars in stage order (Stage 1 Base through Stage 4 Roof) via {@link
   * #appendStockBars(List, String, TimberFramePlan)} and returns an immutable list copy.
   *
   * @param calc engineering calculation result containing per-stage {@link TimberFramePlan}s
   * @return immutable list of {@link StockCuttingBarDto} entries across all active stages
   */
  static List<StockCuttingBarDto> build(ShedCalculationResult calc) {
    List<StockCuttingBarDto> bars = new ArrayList<>();
    appendStockBars(bars, STAGE_BASE, calc.bearerTimberPlan());
    appendStockBars(bars, STAGE_FLOOR, calc.floorTimberPlan());
    appendStockBars(bars, STAGE_WALLS, calc.wallTimberPlan());
    appendStockBars(bars, STAGE_ROOF, calc.roofTimberPlan());
    return List.copyOf(bars);
  }

  /**
   * Appends cutting bar DTOs for a single construction stage when its timber plan has bar patterns.
   *
   * <p>Called by {@link #build(ShedCalculationResult)} for each stage.
   *
   * <p>Skips null or empty plans and converts each {@link StockBarPattern} via {@link
   * #toBarDto(String, String, StockBarPattern)}.
   *
   * @param target mutable accumulator list of bar DTOs
   * @param stage human-readable stage label (e.g., {@code "Stage 2: Floor"})
   * @param plan optimized timber plan for the stage, possibly null
   */
  private static void appendStockBars(
      List<StockCuttingBarDto> target, String stage, TimberFramePlan plan) {
    if (plan == null || plan.barPatterns().isEmpty()) {
      return;
    }
    for (StockBarPattern pattern : plan.barPatterns()) {
      target.add(toBarDto(stage, plan.timberLabel(), pattern));
    }
  }

  /**
   * Maps a single {@link StockBarPattern} into a {@link StockCuttingBarDto} with labeled primary
   * cuts and noggin segments.
   *
   * <p>Called by {@link #appendStockBars(List, String, TimberFramePlan)} for each unique bar
   * pattern.
   *
   * <p>Builds non-noggin {@link StockCutSegmentDto} entries for every length in {@code
   * pattern.primaryCutsMm()}, appends {@code pattern.nogginCount()} noggin segments labeled {@code
   * "Noggin <len>mm"}, and copies stock length, bar count, waste mm, and waste percentage.
   *
   * @param stage human-readable stage label
   * @param timberLabel timber section display label from the parent plan
   * @param pattern optimized cutting pattern for one or more identical stock bars
   * @return populated {@link StockCuttingBarDto}
   */
  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  private static StockCuttingBarDto toBarDto(
      String stage, String timberLabel, StockBarPattern pattern) {
    List<StockCutSegmentDto> segments = new ArrayList<>();
    for (int cutMm : pattern.primaryCutsMm()) {
      segments.add(new StockCutSegmentDto(cutMm + MILLIMETRE_UNIT, cutMm, false));
    }
    for (int i = 0; i < pattern.nogginCount(); i++) {
      segments.add(
          new StockCutSegmentDto(
              "Noggin " + pattern.nogginLengthMm() + MILLIMETRE_UNIT,
              pattern.nogginLengthMm(),
              true));
    }
    return new StockCuttingBarDto(
        stage,
        timberLabel,
        pattern.stockLengthMm(),
        pattern.barCount(),
        segments,
        pattern.wasteMm(),
        pattern.wastePercent());
  }
}
