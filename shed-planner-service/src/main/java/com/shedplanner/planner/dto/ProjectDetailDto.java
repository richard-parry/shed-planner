package com.shedplanner.planner.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProjectDetailDto(
    UUID id,
    String ownerId,
    String name,
    String description,
    Instant createdAt,
    String frontViewSvg,
    String sideViewSvg,
    List<ProjectParameterDto> parameters,
    List<MaterialItemDto> materials,
    List<BuildStageDto> stages,
    List<CutListItemDto> cutList,
    UkPlanningAssessmentDto ukPlanningAssessment,
    DiyChecklistDto diyChecklist,
    List<StructuralCheckDto> structuralChecks,
    List<StockCuttingBarDto> stockCuttingBars,
    Shed3dGeometryDto geometry3d) {

  public ProjectDetailDto {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
    materials = materials == null ? List.of() : List.copyOf(materials);
    stages = stages == null ? List.of() : List.copyOf(stages);
    cutList = cutList == null ? List.of() : List.copyOf(cutList);
    structuralChecks = structuralChecks == null ? List.of() : List.copyOf(structuralChecks);
    stockCuttingBars = stockCuttingBars == null ? List.of() : List.copyOf(stockCuttingBars);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  public ProjectDetailDto(
      UUID id,
      String ownerId,
      String name,
      String description,
      Instant createdAt,
      String frontViewSvg,
      String sideViewSvg,
      List<ProjectParameterDto> parameters,
      List<MaterialItemDto> materials,
      List<BuildStageDto> stages,
      List<CutListItemDto> cutList,
      UkPlanningAssessmentDto ukPlanningAssessment,
      DiyChecklistDto diyChecklist,
      List<StructuralCheckDto> structuralChecks,
      List<StockCuttingBarDto> stockCuttingBars) {
    this(
        id,
        ownerId,
        name,
        description,
        createdAt,
        frontViewSvg,
        sideViewSvg,
        parameters,
        materials,
        stages,
        cutList,
        ukPlanningAssessment,
        diyChecklist,
        structuralChecks,
        stockCuttingBars,
        null);
  }
}
