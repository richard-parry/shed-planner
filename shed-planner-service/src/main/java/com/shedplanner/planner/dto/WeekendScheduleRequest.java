package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Pattern;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record WeekendScheduleRequest(
    String skillLevel,
    Integer buildersCount,
    Integer hoursPerWeekendDay,
    String toolLevel,
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public WeekendScheduleRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public WeekendScheduleRequest(
      String skillLevel, Integer buildersCount, Integer hoursPerWeekendDay, String toolLevel) {
    this(skillLevel, buildersCount, hoursPerWeekendDay, toolLevel, null);
  }
}
