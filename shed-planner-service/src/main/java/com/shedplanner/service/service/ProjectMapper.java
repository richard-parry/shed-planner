package com.shedplanner.service.service;

import com.shedplanner.service.domain.BuildStage;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.dto.BuildStageDto;
import com.shedplanner.service.dto.MaterialItemDto;
import com.shedplanner.service.dto.ProjectDetailDto;
import com.shedplanner.service.dto.ProjectParameterDto;
import com.shedplanner.service.dto.ProjectSummaryDto;
import com.shedplanner.service.dto.StageDiagramDto;
import com.shedplanner.service.dto.StageMaterialDto;
import org.springframework.stereotype.Component;

@Component
public class ProjectMapper {

  public ProjectSummaryDto toSummary(ShedProject project) {
    String frontSvg = project.getFrontViewSvg();
    String sideSvg = project.getSideViewSvg();
    if (frontSvg == null || frontSvg.isBlank() || sideSvg == null || sideSvg.isBlank()) {
      ShedParameters params = ShedParameters.fromProject(project);
      ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
      if (frontSvg == null || frontSvg.isBlank()) {
        frontSvg = ShedElevationSvgBuilder.buildFrontViewSvg(params, calc);
      }
      if (sideSvg == null || sideSvg.isBlank()) {
        sideSvg = ShedElevationSvgBuilder.buildSideViewSvg(params, calc);
      }
    }
    return new ProjectSummaryDto(
        project.getId(),
        project.getName(),
        project.getDescription(),
        project.getCreatedAt(),
        frontSvg,
        sideSvg);
  }

  public ProjectDetailDto toDetail(ShedProject project) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    String frontSvg =
        (project.getFrontViewSvg() != null && !project.getFrontViewSvg().isBlank())
            ? project.getFrontViewSvg()
            : ShedElevationSvgBuilder.buildFrontViewSvg(params, calc);
    String sideSvg =
        (project.getSideViewSvg() != null && !project.getSideViewSvg().isBlank())
            ? project.getSideViewSvg()
            : ShedElevationSvgBuilder.buildSideViewSvg(params, calc);

    return new ProjectDetailDto(
        project.getId(),
        project.getOwnerId(),
        project.getName(),
        project.getDescription(),
        project.getCreatedAt(),
        frontSvg,
        sideSvg,
        project.getParameters().stream()
            .map(p -> new ProjectParameterDto(p.getParamKey(), p.getParamValue(), p.getUnit()))
            .toList(),
        project.getMaterials().stream()
            .map(
                m ->
                    new MaterialItemDto(
                        m.getName(),
                        m.getQuantity(),
                        m.getUnit(),
                        m.getEstimatedCost(),
                        m.getSuggestedSupplier()))
            .toList(),
        project.getStages().stream().map(this::toStageDto).toList(),
        CutListCalculator.buildCutList(params, calc));
  }

  private BuildStageDto toStageDto(BuildStage stage) {
    return new BuildStageDto(
        stage.getStageOrder(),
        stage.getTitle(),
        stage.getInstructions(),
        stage.getMaterials().stream()
            .map(m -> new StageMaterialDto(m.getName(), m.getQuantity(), m.getUnit()))
            .toList(),
        stage.getDiagrams().stream()
            .map(d -> new StageDiagramDto(d.getTitle(), d.getFormat(), d.getContentRef()))
            .toList());
  }
}
