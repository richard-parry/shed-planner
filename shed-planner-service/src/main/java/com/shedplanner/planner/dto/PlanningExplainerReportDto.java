package com.shedplanner.planner.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlanningExplainerReportDto(
    UUID projectId,
    String providerName,
    String modelName,
    Instant generatedAt,
    String planningPlainEnglish,
    String structuralPlainEnglish,
    List<String> keyActionPoints,
    String neighbourCourtesyNote,
    String disclaimer) {

  public PlanningExplainerReportDto {
    keyActionPoints = keyActionPoints == null ? List.of() : List.copyOf(keyActionPoints);
  }
}
