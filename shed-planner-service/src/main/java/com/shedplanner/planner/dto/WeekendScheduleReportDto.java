package com.shedplanner.planner.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record WeekendScheduleReportDto(
    UUID projectId,
    String skillLevel,
    int buildersCount,
    int hoursPerWeekendDay,
    String toolLevel,
    String providerName,
    String modelName,
    Instant generatedAt,
    int estimatedWeekends,
    int totalEstimatedHours,
    String summary,
    List<String> preparationChecklist,
    List<BuildScheduleSessionDto> sessions) {

  public WeekendScheduleReportDto {
    preparationChecklist =
        preparationChecklist == null ? List.of() : List.copyOf(preparationChecklist);
    sessions = sessions == null ? List.of() : List.copyOf(sessions);
  }
}
