package com.shedplanner.planner.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MaterialSubstitutionReportDto(
    UUID projectId,
    String goal,
    String providerName,
    String modelName,
    Instant generatedAt,
    String summary,
    BigDecimal currentEstimatedTotalGbp,
    BigDecimal estimatedNetDeltaGbp,
    List<MaterialSubstitutionOptionDto> options) {

  public MaterialSubstitutionReportDto {
    options = options == null ? List.of() : List.copyOf(options);
  }
}
