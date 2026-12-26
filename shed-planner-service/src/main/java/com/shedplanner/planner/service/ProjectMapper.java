package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.BuildStageDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.MaterialItemDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.StageDiagramDto;
import com.shedplanner.planner.dto.StageMaterialDto;
import java.util.Set;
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
    return toDetail(project, Set.of());
  }

  public ProjectDetailDto toDetail(ShedProject project, Set<String> completedChecklistKeys) {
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

    UkPlanningInputs planningInputs = UkPlanningInputs.fromProject(project);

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
                        m.getSuggestedSupplier(),
                        MaterialCategoryClassifier.classify(m.getName(), project.getStages())))
            .toList(),
        project.getStages().stream().map(this::toStageDto).toList(),
        CutListCalculator.buildCutList(params, calc),
        UkPlanningPermissionEvaluator.evaluate(params, calc, planningInputs),
        DiyChecklistBuilder.build(params, calc, completedChecklistKeys),
        StructuralScreeningEvaluator.evaluate(params, calc),
        StockCuttingBarBuilder.build(calc),
        Shed3dGeometryBuilder.build(params, calc));
  }

  public DiyChecklistDto toDiyChecklist(ShedProject project, Set<String> completedChecklistKeys) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    return DiyChecklistBuilder.build(params, calc, completedChecklistKeys);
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
