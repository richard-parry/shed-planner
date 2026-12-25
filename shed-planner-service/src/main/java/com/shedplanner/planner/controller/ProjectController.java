package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.CreateProjectRequest;
import com.shedplanner.planner.dto.DiyChecklistDto;
import com.shedplanner.planner.dto.ProjectDetailDto;
import com.shedplanner.planner.dto.ProjectPreviewDto;
import com.shedplanner.planner.dto.ProjectPreviewRequest;
import com.shedplanner.planner.dto.ProjectSummaryDto;
import com.shedplanner.planner.dto.UpdateChecklistItemRequest;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
@RequiredArgsConstructor
public class ProjectController {

  private final ProjectService projectService;

  @GetMapping
  public ResponseEntity<List<ProjectSummaryDto>> listProjects(
      @AuthenticationPrincipal AuthenticatedUser user) {
    return ResponseEntity.ok(projectService.listProjectsForUser(user.userId()));
  }

  @PostMapping("/preview")
  public ResponseEntity<ProjectPreviewDto> previewProject(
      @Valid @RequestBody ProjectPreviewRequest request) {
    return ResponseEntity.ok(projectService.previewProject(request));
  }

  @PostMapping
  public ResponseEntity<ProjectDetailDto> createProject(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody CreateProjectRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createProject(user.userId(), request));
  }

  @GetMapping("/{id}")
  public ResponseEntity<ProjectDetailDto> getProject(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return ResponseEntity.ok(projectService.getProjectForUser(id, user.userId()));
  }

  @PutMapping("/{id}")
  public ResponseEntity<ProjectDetailDto> updateProject(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody CreateProjectRequest request) {
    return ResponseEntity.ok(projectService.updateProject(id, user.userId(), request));
  }

  @PutMapping("/{id}/checklist")
  public ResponseEntity<DiyChecklistDto> updateChecklistItem(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateChecklistItemRequest request) {
    return ResponseEntity.ok(projectService.updateChecklistItem(id, user.userId(), request));
  }
}
