package com.shedplanner.planner.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record DesignAuditReportDto(
    UUID projectId,
    String providerName,
    String modelName,
    Instant generatedAt,
    String overallVerdict,
    String executiveSummary,
    BigDecimal estimatedPotentialSavingsGbp,
    List<DesignAuditFindingDto> findings) {

  public DesignAuditReportDto {
    findings = findings == null ? List.of() : List.copyOf(findings);
  }
}
