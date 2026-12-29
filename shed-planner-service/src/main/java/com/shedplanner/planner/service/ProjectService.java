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
import com.shedplanner.planner.repository.ProjectAiReportRepository;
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
@SuppressWarnings("PMD.CouplingBetweenObjects")
public class ProjectService {

  private final ShedProjectRepository projectRepository;
  private final ProjectChecklistStateRepository checklistStateRepository;
  private final ProjectVisualRepository projectVisualRepository;
  private final ProjectPriceCheckRepository projectPriceCheckRepository;
  private final ProjectAiReportRepository projectAiReportRepository;
  private final BasePlanGenerator basePlanGenerator;
  private final ProjectMapper projectMapper;

  /**
   * Lists summary representations of all shed projects owned by the specified user.
   *
   * <p>Fetches projects ordered by creation timestamp descending inside a read-only transaction and
   * maps each entity via {@code projectMapper.toSummary}.
   *
   * @param ownerId identifier of the authenticated project owner
   * @return list of {@link ProjectSummaryDto} records ordered newest-first
   */
  @Transactional(readOnly = true)
  public List<ProjectSummaryDto> listProjectsForUser(String ownerId) {
    return projectRepository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream()
        .map(projectMapper::toSummary)
        .toList();
  }

  /**
   * Retrieves the full detail view of a single project owned by the specified user.
   *
   * <p>Loads the {@link ShedProject} by ID and owner ID, throws {@link ProjectNotFoundException} if
   * missing, and maps it together with the user's completed DIY checklist item keys.
   *
   * @param id unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @return full {@link ProjectDetailDto} including generated plans and checklist completion state
   * @throws ProjectNotFoundException if no project matches {@code id} and {@code ownerId}
   */
  @Transactional(readOnly = true)
  public ProjectDetailDto getProjectForUser(UUID id, String ownerId) {
    ShedProject project =
        projectRepository
            .findByIdAndOwnerId(id, ownerId)
            .orElseThrow(() -> new ProjectNotFoundException("Project not found: " + id));
    return projectMapper.toDetail(project, findCompletedChecklistKeys(id, ownerId));
  }

  /**
   * Computes a transient project preview without persisting any database state.
   *
   * <p>Delegates to {@code ProjectPreviewBuilder.buildPreview} using the configured {@code
   * basePlanGenerator} inside a read-only transaction.
   *
   * @param request preview parameters describing dimensions, construction choices, and openings
   * @return calculated {@link ProjectPreviewDto} containing materials, cut list, and diagrams
   */
  @Transactional(readOnly = true)
  public ProjectPreviewDto previewProject(ProjectPreviewRequest request) {
    return ProjectPreviewBuilder.buildPreview(basePlanGenerator, request);
  }

  /**
   * Creates and persists a new shed project with its generated starter construction plan.
   *
   * <p>Constructs a {@link ShedProject} with trimmed name and description and current timestamps,
   * applies and validates request parameters via {@link ProjectUpdateSupport}, populates materials,
   * build stages, diagrams, and cut list via {@code basePlanGenerator.populateStarterPlan}, saves
   * the entity, and returns its detail DTO with an empty checklist completion set.
   *
   * @param ownerId identifier of the user creating the project
   * @param request creation payload containing name, description, and design parameters
   * @return newly persisted {@link ProjectDetailDto}
   * @throws IllegalArgumentException if manual opening validation fails
   */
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
      projectAiReportRepository.deleteByProjectIdAndOwnerId(id, ownerId);
    } else {
      projectAiReportRepository.deleteByProjectIdAndOwnerIdAndReportType(
          id, ownerId, ProjectAiAdvisorService.REPORT_PLANNING_EXPLAINER);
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

  /**
   * Toggles the completion status of a single DIY checklist item for a user-owned project.
   *
   * <p>Verifies project ownership, trims {@code request.itemKey()}, and either upserts a {@link
   * ProjectChecklistState} row with the current timestamp (when {@code completed} is {@code true})
   * or deletes any existing row for that key (when {@code false}), then returns the refreshed
   * {@link DiyChecklistDto}.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the authenticated project owner
   * @param request checklist item key and desired completion state
   * @return updated {@link DiyChecklistDto} reflecting current completion ticks
   * @throws ProjectNotFoundException if the project does not exist or is not owned by {@code
   *     ownerId}
   */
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

  /**
   * Collects the set of completed DIY checklist item keys persisted for a project and owner.
   *
   * <p>Queries {@code checklistStateRepository.findByProjectIdAndOwnerId} and extracts {@code
   * ProjectChecklistState::getItemKey} into a {@link Set}.
   *
   * @param projectId unique identifier of the project
   * @param ownerId identifier of the project owner
   * @return set of completed checklist item keys
   */
  private Set<String> findCompletedChecklistKeys(UUID projectId, String ownerId) {
    return checklistStateRepository.findByProjectIdAndOwnerId(projectId, ownerId).stream()
        .map(ProjectChecklistState::getItemKey)
        .collect(Collectors.toSet());
  }
}
