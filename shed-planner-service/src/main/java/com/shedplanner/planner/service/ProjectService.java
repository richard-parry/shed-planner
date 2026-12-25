package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectChecklistState;
import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectParameterDto;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.repository.ProjectChecklistStateRepository;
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

  @Transactional
  public ProjectDetailDto createProject(String ownerId, CreateProjectRequest request) {
    Instant now = Instant.now();
    ShedProject project =
        new ShedProject(ownerId, request.name().trim(), request.description().trim(), now, now);

    request.parameters().stream().map(this::toParameter).forEach(project::addParameter);

    basePlanGenerator.populateStarterPlan(project);
    ShedProject saved = projectRepository.save(project);
    return projectMapper.toDetail(saved, Set.of());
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

  private ProjectParameter toParameter(ProjectParameterDto param) {
    return new ProjectParameter(
        param.key().trim(), param.value().trim(), trimOrEmpty(param.unit()));
  }

  private String trimOrEmpty(String value) {
    return value == null ? "" : value.trim();
  }
}
