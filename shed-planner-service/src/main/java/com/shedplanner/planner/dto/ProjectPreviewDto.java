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
    PreviewPlanningStatusDto planningStatus,
    Shed3dGeometryDto geometry3d,
    List<OpeningValidationIssueDto> openingValidationIssues) {

  public ProjectPreviewDto {
    costBreakdown = costBreakdown == null ? List.of() : List.copyOf(costBreakdown);
    openingValidationIssues =
        openingValidationIssues == null ? List.of() : List.copyOf(openingValidationIssues);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ProjectPreviewDto(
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
    this(
        frontViewSvg,
        sideViewSvg,
        floorFramingSvg,
        widthMeters,
        lengthMeters,
        footprintAreaM2,
        eavesHeightMeters,
        ridgeHeightMeters,
        roofPitchDegrees,
        roofPitchSummary,
        estimatedTotalCost,
        costBreakdown,
        planningStatus,
        null,
        List.of());
  }
}
