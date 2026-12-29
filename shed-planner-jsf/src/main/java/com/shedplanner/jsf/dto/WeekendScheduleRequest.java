package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WeekendScheduleRequest(
    String skillLevel,
    Integer buildersCount,
    Integer hoursPerWeekendDay,
    String toolLevel,
    String providerOverride) {

  public WeekendScheduleRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public WeekendScheduleRequest(
      String skillLevel, Integer buildersCount, Integer hoursPerWeekendDay, String toolLevel) {
    this(skillLevel, buildersCount, hoursPerWeekendDay, toolLevel, null);
  }
}
