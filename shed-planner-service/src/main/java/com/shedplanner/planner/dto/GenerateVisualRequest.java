package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenerateVisualRequest(
    @Size(max = 250, message = "Garden setting note must be at most 250 characters")
        String settingNote,
    @Pattern(
            regexp = "^(|16:9|4:3|3:2|1:1)$",
            message = "Aspect ratio must be one of 16:9, 4:3, 3:2, or 1:1")
        String aspectRatio,
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public GenerateVisualRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public GenerateVisualRequest(String settingNote, String aspectRatio) {
    this(settingNote, aspectRatio, null);
  }
}
