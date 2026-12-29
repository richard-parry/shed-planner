package com.shedplanner.planner.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenerateVisualViewRequest(
    @Size(max = 250, message = "Garden setting note must be at most 250 characters")
        String settingNote,
    @Pattern(
            regexp = "^(|16:9|4:3|3:2|1:1)$",
            message = "Aspect ratio must be one of 16:9, 4:3, 3:2, or 1:1")
        String aspectRatio,
    @Min(value = 1, message = "Seed must be a positive integer") Integer seed,
    boolean resetExisting,
    @Pattern(
            regexp = AiProviderOverrideNormalizer.PATTERN,
            flags = Pattern.Flag.CASE_INSENSITIVE,
            message = AiProviderOverrideNormalizer.MESSAGE)
        String providerOverride) {

  public GenerateVisualViewRequest {
    providerOverride = AiProviderOverrideNormalizer.normalize(providerOverride);
  }

  public GenerateVisualViewRequest(
      String settingNote, String aspectRatio, Integer seed, boolean resetExisting) {
    this(settingNote, aspectRatio, seed, resetExisting, null);
  }
}
