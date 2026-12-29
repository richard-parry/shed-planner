package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Pattern;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PlanningExplainerRequest(
    String neighbourName,
    String plannedStartNote,
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public PlanningExplainerRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public PlanningExplainerRequest(String neighbourName, String plannedStartNote) {
    this(neighbourName, plannedStartNote, null);
  }
}
