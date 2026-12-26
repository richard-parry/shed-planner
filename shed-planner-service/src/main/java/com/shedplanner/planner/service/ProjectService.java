package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectChecklistState;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import com.shedplanner.planner.dto.ProjectPreviewRequest;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.repository.ProjectChecklistStateRepository;
import com.shedplanner.planner.repository.ProjectPriceCheckRepository;
import com.shedplanner.planner.repository.ProjectVisualRepository;
import com.shedplanner.planner.repository.ShedProjectRepository;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectService {

  private final ShedProjectRepository projectRepository;
  private final ProjectChecklistStateRepository checklistStateRepository;
  private final ProjectVisualRepository projectVisualRepository;
  private final ProjectPriceCheckRepository projectPriceCheckRepository;
  private final BasePlanGenerator basePlanGenerator;
  private final ProjectMapper projectMapper;

  @Transactional(readOnly = true)
  public List<ProjectSummaryDto> listProjectsForUser(String ownerId) {
    return projectRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
        .map(projectMapper::toSummary)
        .toList();
  }

  @Transactional(readOnly = true)
  public ProjectDetailDto getProjectForUser(UUID id, String ownerId) {
    ShedProject project =
        projectRepository
            .findByIdAndOwnerId(id, ownerId)
            .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + id));
    return projectMapper.toDetail(project, findCompletedChecklistKeys(id, ownerId));
  }

  @Transactional(readOnly = true)
  public ProjectPreviewDto previewProject(ProjectPreviewRequest request) {
    return ProjectPreviewBuilder.buildPreview(basePlanGenerator, request);
  }

  @Transactional
  public ProjectDetailDto createProject(String ownerId, CreateProjectRequest request) {
    Instant now = Instant.now();
    ShedProject project =
        new ShedProject(ownerId, request.name().trim(), request.description().trim(), now, now);

    ProjectUpdateSupport.applyParameters(project, request.parameters());
    ProjectUpdateSupport.validateManualOpenings(project);

    basePlanGenerator.populateStarterPlan(project);
    ShedProject saved = projectRepository.save(project);
    return projectMapper.toDetail(saved, Set.of());
  }

  /**
   * Updates an existing project's name, description, and design parameters in place, recalculating
   * materials, build stages, stage diagrams, elevation SVGs, cut list, and UK planning assessment
   * while preserving project ID, ownership, creation timestamp, and compatible checklist ticks.
   *
   * <p>Stale cached artifact policy: if physical {@link ShedParameters} changed (dimensions, roof,
   * base, cladding, framing, or openings), any cached {@code ProjectVisual} and {@code
   * ProjectPriceCheck} rows are deleted so users do not see outdated renders or prices. If only
   * metadata (name, description) or UK planning site fields changed, cached visuals and price
   * checks are preserved.
   */
  @Transactional
  public ProjectDetailDto updateProject(UUID id, String ownerId, CreateProjectRequest request) {
    ShedProject project =
        projectRepository
            .findByIdAndOwnerId(id, ownerId)
            .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + id));

    ShedParameters previousParams = ProjectUpdateSupport.snapshotDesignParameters(project);
    project.setName(request.name().trim());
    project.setDescription(request.description().trim());
    project.setUpdatedAt(Instant.now());

    project.clearDesignData();
    ProjectUpdateSupport.applyParameters(project, request.parameters());
    ProjectUpdateSupport.validateManualOpenings(project);
    basePlanGenerator.populateStarterPlan(project);

    if (ProjectUpdateSupport.designParametersChanged(previousParams, project)) {
      projectVisualRepository
          .findByProjectIdAndOwnerId(id, ownerId)
          .ifPresent(projectVisualRepository::delete);
      projectPriceCheckRepository
          .findByProjectIdAndOwnerId(id, ownerId)
          .ifPresent(projectPriceCheckRepository::delete);
    }

    ShedProject saved = projectRepository.save(project);
    List<ProjectChecklistState> existingStates =
        checklistStateRepository.findByProjectIdAndOwnerId(id, ownerId);
    Set<String> completedKeys =
        existingStates.stream().map(ProjectChecklistState::getItemKey).collect(Collectors.toSet());

    ProjectDetailDto detail = projectMapper.toDetail(saved, completedKeys);
    List<ProjectChecklistState> obsolete =
        ProjectUpdateSupport.findObsoleteChecklistStates(existingStates, detail.diyChecklist());
    if (!obsolete.isEmpty()) {
      checklistStateRepository.deleteAll(obsolete);
    }
    return detail;
  }

  @Transactional
  public DiyChecklistDto updateChecklistItem(
      UUID projectId, String ownerId, UpdateChecklistItemRequest request) {
    ShedProject project =
        projectRepository
            .findByIdAndOwnerId(projectId, ownerId)
            .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + projectId));
    String key = request.itemKey().trim();
    if (request.completed()) {
      Instant now = Instant.now();
      ProjectChecklistState state =
          checklistStateRepository
              .findByProjectIdAndOwnerIdAndItemKey(projectId, ownerId, key)
              .map(
                  existing -> {
                    existing.setUpdatedAt(now);
                    return existing;
                  })
              .orElseGet(() -> new ProjectChecklistState(projectId, ownerId, key, now));
      checklistStateRepository.save(state);
    } else {
      checklistStateRepository.deleteByProjectIdAndOwnerIdAndItemKey(projectId, ownerId, key);
    }
    return projectMapper.toDiyChecklist(project, findCompletedChecklistKeys(projectId, ownerId));
  }

  private Set<String> findCompletedChecklistKeys(UUID projectId, String ownerId) {
    return checklistStateRepository.findByProjectIdAndOwnerId(projectId, ownerId).stream()
        .map(ProjectChecklistState::getItemKey)
        .collect(Collectors.toSet());
  }
}
