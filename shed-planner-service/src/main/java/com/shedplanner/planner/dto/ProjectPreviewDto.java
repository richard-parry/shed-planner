package com.shedplanner.planner.dto;

import java.math.BigDecimal;
import java.util.List;

public record ProjectPreviewDto(
    String frontViewSvg,
    String sideViewSvg,
    String floorFramingSvg,
    double widthMeters,
    double lengthMeters,
    double footprintAreaM2,
    double eavesHeightMeters,
    double ridgeHeightMeters,
    double roofPitchDegrees,
    String roofPitchSummary,
    BigDecimal estimatedTotalCost,
    List<PreviewCostCategoryDto> costBreakdown,
    PreviewPlanningStatusDto planningStatus) {

  public ProjectPreviewDto {
    costBreakdown = costBreakdown == null ? List.of() : List.copyOf(costBreakdown);
  }
}
