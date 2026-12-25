package com.shedplanner.planner.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectPriceCheckDto(
    UUID projectId,
    String region,
    String modelName,
    String summary,
    BigDecimal staticTotalGbp,
    BigDecimal liveTotalGbp,
    BigDecimal differenceGbp,
    Instant checkedAt,
    List<MaterialPriceComparisonDto> items,
    List<PriceCitationDto> sources,
    List<String> searchQueries) {

  public ProjectPriceCheckDto {
    items = items == null ? List.of() : List.copyOf(items);
    sources = sources == null ? List.of() : List.copyOf(sources);
    searchQueries = searchQueries == null ? List.of() : List.copyOf(searchQueries);
  }
}
