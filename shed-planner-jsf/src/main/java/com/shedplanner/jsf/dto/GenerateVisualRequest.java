package com.shedplanner.jsf.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenerateVisualRequest(
    String settingNote, String aspectRatio, String providerOverride) {

  public GenerateVisualRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public GenerateVisualRequest(String settingNote, String aspectRatio) {
    this(settingNote, aspectRatio, null);
  }
}
