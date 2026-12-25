package com.shedplanner.planner.dto;

import java.util.List;

public record StockCuttingBarDto(
    String stage,
    String material,
    int stockLengthMm,
    int barCount,
    List<StockCutSegmentDto> cuts,
    int wasteMm,
    double wastePercent) {

  public StockCuttingBarDto {
    cuts = cuts == null ? List.of() : List.copyOf(cuts);
  }
}
