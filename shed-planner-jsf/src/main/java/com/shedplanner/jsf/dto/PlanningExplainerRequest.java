package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record PlanningExplainerRequest(
    String neighbourName, String plannedStartNote, String providerOverride) {

  public PlanningExplainerRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public PlanningExplainerRequest(String neighbourName, String plannedStartNote) {
    this(neighbourName, plannedStartNote, null);
  }
}
