package com.shedplanner.planner.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectVisualDto(
    UUID projectId,
    String mimeType,
    String imageBase64,
    String settingNote,
    String aspectRatio,
    String modelName,
    Instant generatedAt,
    List<ProjectVisualViewDto> views) {

  public ProjectVisualDto {
    views = views == null ? List.of() : List.copyOf(views);
  }

  public ProjectVisualDto(
      UUID projectId,
      String mimeType,
      String imageBase64,
      String settingNote,
      String aspectRatio,
      String modelName,
      Instant generatedAt) {
    this(
        projectId,
        mimeType,
        imageBase64,
        settingNote,
        aspectRatio,
        modelName,
        generatedAt,
        List.of());
  }
}
