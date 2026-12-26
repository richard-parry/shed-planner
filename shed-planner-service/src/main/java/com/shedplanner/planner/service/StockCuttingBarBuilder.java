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

  static List<StockCuttingBarDto> build(ShedCalculationResult calc) {
    List<StockCuttingBarDto> bars = new ArrayList<>();
    appendStockBars(bars, STAGE_BASE, calc.bearerTimberPlan());
    appendStockBars(bars, STAGE_FLOOR, calc.floorTimberPlan());
    appendStockBars(bars, STAGE_WALLS, calc.wallTimberPlan());
    appendStockBars(bars, STAGE_ROOF, calc.roofTimberPlan());
    return List.copyOf(bars);
  }

  private static void appendStockBars(
      List<StockCuttingBarDto> target, String stage, TimberFramePlan plan) {
    if (plan == null || plan.barPatterns().isEmpty()) {
      return;
    }
    for (StockBarPattern pattern : plan.barPatterns()) {
      target.add(toBarDto(stage, plan.timberLabel(), pattern));
    }
  }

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
