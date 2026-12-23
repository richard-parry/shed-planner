package com.shedplanner.service.service;

import com.shedplanner.service.domain.ProjectParameter;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.dto.CreateProjectRequest;
import com.shedplanner.service.dto.ProjectDetailDto;
import com.shedplanner.service.dto.ProjectParameterDto;
import com.shedplanner.service.dto.ProjectSummaryDto;
import com.shedplanner.service.repository.ShedProjectRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectService {

  private final ShedProjectRepository projectRepository;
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
    return projectMapper.toDetail(project);
  }

  @Transactional
  public ProjectDetailDto createProject(String ownerId, CreateProjectRequest request) {
    Instant now = Instant.now();
    ShedProject project =
        new ShedProject(ownerId, request.name().trim(), request.description().trim(), now, now);

    request.parameters().stream().map(this::toParameter).forEach(project::addParameter);

    basePlanGenerator.populateStarterPlan(project);
    ShedProject saved = projectRepository.save(project);
    return projectMapper.toDetail(saved);
  }

  private ProjectParameter toParameter(ProjectParameterDto param) {
    return new ProjectParameter(
        param.key().trim(), param.value().trim(), trimOrEmpty(param.unit()));
  }

  private String trimOrEmpty(String value) {
    return value == null ? "" : value.trim();
  }
}
