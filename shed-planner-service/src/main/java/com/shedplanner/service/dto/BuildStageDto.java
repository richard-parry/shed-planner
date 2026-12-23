package com.shedplanner.service.dto;

import java.util.List;

public record BuildStageDto(
    int stageOrder,
    String title,
    String instructions,
    List<StageMaterialDto> materials,
    List<StageDiagramDto> diagrams) {

  public BuildStageDto {
    materials = materials == null ? List.of() : List.copyOf(materials);
    diagrams = diagrams == null ? List.of() : List.copyOf(diagrams);
  }
}
