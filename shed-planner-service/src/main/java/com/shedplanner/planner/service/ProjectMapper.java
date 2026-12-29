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

  /**
   * Maps a {@code ShedProject} entity into a lightweight {@code ProjectSummaryDto} for list views.
   *
   * <p>Reuses stored {@code frontViewSvg} and {@code sideViewSvg} values when both are non-blank;
   * otherwise computes {@code ShedParameters} and {@code ShedCalculationResult} once and renders
   * any missing elevation SVG via {@code ShedElevationSvgBuilder}.
   *
   * @param project shed project entity to summarize
   * @return summary DTO with metadata and front/side elevation SVGs
   */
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

  /**
   * Maps a {@code ShedProject} entity into a full {@code ProjectDetailDto} with no completed DIY
   * checklist items.
   *
   * <p>Delegates to {@code toDetail(project, Set.of())}.
   *
   * @param project shed project entity to convert
   * @return detailed project DTO
   */
  public ProjectDetailDto toDetail(ShedProject project) {
    return toDetail(project, Set.of());
  }

  /**
   * Maps a {@code ShedProject} entity and completed checklist state into a complete {@code
   * ProjectDetailDto}.
   *
   * <p>Derives {@code ShedParameters}, {@code ShedCalculationResult}, and {@code UkPlanningInputs},
   * reuses or regenerates elevation SVGs via {@code ShedElevationSvgBuilder}, maps parameters,
   * classified materials ({@code MaterialCategoryClassifier}), and build stages, and computes the
   * cut list, UK planning assessment, DIY checklist, structural screening checks, stock cutting
   * bars, and 3D shed geometry.
   *
   * @param project shed project entity to convert
   * @param completedChecklistKeys set of DIY checklist item keys already marked complete
   * @return fully populated {@code ProjectDetailDto}
   */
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

  /**
   * Builds a {@code DiyChecklistDto} for a shed project incorporating the caller's completed item
   * keys.
   *
   * <p>Extracts {@code ShedParameters} and {@code ShedCalculationResult} from {@code project} and
   * delegates checklist construction to {@code DiyChecklistBuilder.build}.
   *
   * @param project shed project entity whose checklist is generated
   * @param completedChecklistKeys set of checklist keys currently marked complete
   * @return generated DIY checklist DTO
   */
  public DiyChecklistDto toDiyChecklist(ShedProject project, Set<String> completedChecklistKeys) {
    ShedParameters params = ShedParameters.fromProject(project);
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    return DiyChecklistBuilder.build(params, calc, completedChecklistKeys);
  }

  /**
   * Maps a {@code BuildStage} domain entity into a {@code BuildStageDto}.
   *
   * <p>Copies stage ordering, title, and instructions, and converts the stage's material and
   * diagram collections into {@code StageMaterialDto} and {@code StageDiagramDto} lists.
   *
   * @param stage build stage entity to convert
   * @return mapped {@code BuildStageDto}
   */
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
