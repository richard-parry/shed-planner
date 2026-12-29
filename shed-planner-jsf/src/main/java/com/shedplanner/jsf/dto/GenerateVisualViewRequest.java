package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenerateVisualViewRequest(
    String settingNote,
    String aspectRatio,
    Integer seed,
    boolean resetExisting,
    String providerOverride) {

  public GenerateVisualViewRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public GenerateVisualViewRequest(
      String settingNote, String aspectRatio, Integer seed, boolean resetExisting) {
    this(settingNote, aspectRatio, seed, resetExisting, null);
  }
}
