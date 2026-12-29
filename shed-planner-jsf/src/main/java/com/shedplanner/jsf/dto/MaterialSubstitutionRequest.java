package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record MaterialSubstitutionRequest(String goal, String providerOverride) {

  public MaterialSubstitutionRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public MaterialSubstitutionRequest(String goal) {
    this(goal, null);
  }
}
