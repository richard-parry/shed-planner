package com.shedplanner.service.dto;

import java.util.List;

public record UkPlanningAssessmentDto(
    boolean enabled,
    String status,
    String headline,
    String summary,
    double overallHeightMeters,
    double eavesHeightMeters,
    double floorAreaM2,
    List<PlanningRuleCheckDto> checks,
    List<String> advisoryNotes) {

  public UkPlanningAssessmentDto {
    checks = checks == null ? List.of() : List.copyOf(checks);
    advisoryNotes = advisoryNotes == null ? List.of() : List.copyOf(advisoryNotes);
  }
}
