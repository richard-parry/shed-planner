package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Pattern;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MaterialSubstitutionRequest(
    String goal,
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public MaterialSubstitutionRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public MaterialSubstitutionRequest(String goal) {
    this(goal, null);
  }
}
