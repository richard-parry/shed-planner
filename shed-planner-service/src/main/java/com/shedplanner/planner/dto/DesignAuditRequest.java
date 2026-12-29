package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Pattern;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record DesignAuditRequest(
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public DesignAuditRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }
}
