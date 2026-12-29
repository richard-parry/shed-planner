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

  /**
   * Converts incoming parameter DTOs and attaches them to the target {@link ShedProject}.
   *
   * <p>Maps each {@link ProjectParameterDto} through {@link #toParameter(ProjectParameterDto)} and
   * registers it on {@code project} via {@code project.addParameter}.
   *
   * @param project target project entity receiving the parameters
   * @param parameterDtos list of parameter DTOs from the create or update request
   */
  static void applyParameters(ShedProject project, List<ProjectParameterDto> parameterDtos) {
    parameterDtos.stream().map(ProjectUpdateSupport::toParameter).forEach(project::addParameter);
  }

  /**
   * Validates custom door and window placements when the project uses manual openings mode.
   *
   * <p>Extracts {@link ShedParameters} from {@code project} and returns early if {@code
   * manualMode()} is disabled. Otherwise runs {@code ShedPlanCalculator.calculate} and {@code
   * OpeningLayoutEngine.validate}, throwing an {@link IllegalArgumentException} with the joined
   * issue messages if any placement conflicts or constraints are violated.
   *
   * @param project project whose applied parameters should be validated
   * @throws IllegalArgumentException if manual openings validation produces one or more issues
   */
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

  /**
   * Maps a single {@link ProjectParameterDto} into a trimmed {@link ProjectParameter} entity.
   *
   * <p>Trims both {@code key} and {@code value} and normalizes a {@code null} or padded {@code
   * unit} via {@link #trimOrEmpty(String)}.
   *
   * @param param source parameter DTO
   * @return constructed {@link ProjectParameter} domain object
   */
  private static ProjectParameter toParameter(ProjectParameterDto param) {
    return new ProjectParameter(
        param.key().trim(), param.value().trim(), trimOrEmpty(param.unit()));
  }

  /**
   * Captures the current parsed {@link ShedParameters} snapshot for later change detection.
   *
   * <p>Delegates directly to {@code ShedParameters.fromProject(project)} prior to mutating a
   * project's parameters during an update.
   *
   * @param project project whose current design parameters should be snapshotted
   * @return immutable {@link ShedParameters} value snapshot
   */
  static ShedParameters snapshotDesignParameters(ShedProject project) {
    return ShedParameters.fromProject(project);
  }

  /**
   * Determines whether physical or design parameters changed between an earlier snapshot and an
   * updated project.
   *
   * <p>Re-parses {@code ShedParameters.fromProject(updatedProject)} and compares it using value
   * equality against {@code before}.
   *
   * @param before parameter snapshot captured prior to the update
   * @param updatedProject project after applying the updated parameters
   * @return {@code true} if the parsed {@link ShedParameters} differ; {@code false} otherwise
   */
  static boolean designParametersChanged(ShedParameters before, ShedProject updatedProject) {
    return !before.equals(ShedParameters.fromProject(updatedProject));
  }

  /**
   * Identifies persisted checklist state rows whose item keys no longer exist in the regenerated
   * DIY checklist.
   *
   * <p>Returns an empty list when {@code existingStates} is empty or {@code checklist} is {@code
   * null}; otherwise collects all active keys via {@link #collectChecklistKeys(DiyChecklistDto)}
   * and returns the subset of {@code existingStates} not present in that set.
   *
   * @param existingStates persisted checklist completion rows for the project
   * @param checklist newly generated DIY checklist for the updated project
   * @return list of obsolete {@link ProjectChecklistState} entities safe to delete
   */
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

  /**
   * Gathers every checklist item key across all sections of a {@link DiyChecklistDto}.
   *
   * <p>Aggregates keys from {@code toolsAndPpe}, {@code baseGotchas}, {@code roofGotchas}, and
   * {@code costTips} into a single {@link HashSet}.
   *
   * @param checklist generated DIY checklist DTO
   * @return set of all valid item keys in {@code checklist}
   */
  private static Set<String> collectChecklistKeys(DiyChecklistDto checklist) {
    Set<String> keys = new HashSet<>();
    addItemKeys(keys, checklist.toolsAndPpe());
    addItemKeys(keys, checklist.baseGotchas());
    addItemKeys(keys, checklist.roofGotchas());
    addItemKeys(keys, checklist.costTips());
    return keys;
  }

  /**
   * Appends all {@code itemKey()} values from a checklist section into the target set.
   *
   * <p>Iterates over {@code items} and adds each {@code ChecklistItemDto.itemKey()} to {@code
   * target}.
   *
   * @param target mutable set collecting valid checklist keys
   * @param items list of checklist items from a single section
   */
  private static void addItemKeys(Set<String> target, List<ChecklistItemDto> items) {
    for (ChecklistItemDto item : items) {
      target.add(item.itemKey());
    }
  }

  /**
   * Returns a trimmed string or {@code ""} when the input is {@code null}.
   *
   * <p>Avoids null-pointer errors when normalizing optional parameter units.
   *
   * @param value nullable string to normalize
   * @return trimmed string, or empty string if {@code value} is {@code null}
   */
  private static String trimOrEmpty(String value) {
    return value == null ? "" : value.trim();
  }
}
