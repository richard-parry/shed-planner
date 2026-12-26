package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectChecklistState;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.OpeningValidationIssueDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Stateless helpers for applying project parameters and reconciling checklist state on update. */
final class ProjectUpdateSupport {

  private ProjectUpdateSupport() {}

  static void applyParameters(ShedProject project, List<ProjectParameterDto> parameterDtos) {
    parameterDtos.stream().map(ProjectUpdateSupport::toParameter).forEach(project::addParameter);
  }

  static void validateManualOpenings(ShedProject project) {
    ShedParameters params = ShedParameters.fromProject(project);
    if (!params.openingsConfig().manualMode()) {
      return;
    }
    ShedCalculationResult calc = ShedPlanCalculator.calculate(params);
    List<OpeningValidationIssueDto> issues =
        OpeningLayoutEngine.validate(params.openingsConfig().manualOpenings(), params, calc);
    if (!issues.isEmpty()) {
      String summary =
          issues.stream().map(OpeningValidationIssueDto::message).collect(Collectors.joining(" "));
      throw new IllegalArgumentException(summary);
    }
  }

  private static ProjectParameter toParameter(ProjectParameterDto param) {
    return new ProjectParameter(
        param.key().trim(), param.value().trim(), trimOrEmpty(param.unit()));
  }

  static ShedParameters snapshotDesignParameters(ShedProject project) {
    return ShedParameters.fromProject(project);
  }

  static boolean designParametersChanged(ShedParameters before, ShedProject updatedProject) {
    return !before.equals(ShedParameters.fromProject(updatedProject));
  }

  static List<ProjectChecklistState> findObsoleteChecklistStates(
      List<ProjectChecklistState> existingStates, DiyChecklistDto checklist) {
    if (existingStates.isEmpty() || checklist == null) {
      return List.of();
    }
    Set<String> validKeys = collectChecklistKeys(checklist);
    return existingStates.stream()
        .filter(state -> !validKeys.contains(state.getItemKey()))
        .toList();
  }

  private static Set<String> collectChecklistKeys(DiyChecklistDto checklist) {
    Set<String> keys = new HashSet<>();
    addItemKeys(keys, checklist.toolsAndPpe());
    addItemKeys(keys, checklist.baseGotchas());
    addItemKeys(keys, checklist.roofGotchas());
    addItemKeys(keys, checklist.costTips());
    return keys;
  }

  private static void addItemKeys(Set<String> target, List<ChecklistItemDto> items) {
    for (ChecklistItemDto item : items) {
      target.add(item.itemKey());
    }
  }

  private static String trimOrEmpty(String value) {
    return value == null ? "" : value.trim();
  }
}
