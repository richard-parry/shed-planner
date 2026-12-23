package com.shedplanner.service.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectDetailDto(
    UUID id,
    String ownerId,
    String name,
    String description,
    Instant createdAt,
    List<ProjectParameterDto> parameters,
    List<MaterialItemDto> materials,
    List<BuildStageDto> stages) {

  public ProjectDetailDto {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
    materials = materials == null ? List.of() : List.copyOf(materials);
    stages = stages == null ? List.of() : List.copyOf(stages);
  }
}
