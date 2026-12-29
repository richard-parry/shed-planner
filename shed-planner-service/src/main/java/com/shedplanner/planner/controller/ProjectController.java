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

  /**
   * Lists summary information for all shed projects owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectService#listProjectsForUser(String)} using {@code user.userId()}
   * to fetch owned projects ordered by creation timestamp descending and map them to {@link
   * ProjectSummaryDto} items, returning HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @return a {@code ResponseEntity} containing the user's list of {@link ProjectSummaryDto}
   *     entries
   */
  @GetMapping
  public ResponseEntity<List<ProjectSummaryDto>> listProjects(
      @AuthenticationPrincipal AuthenticatedUser user) {
    return ResponseEntity.ok(projectService.listProjectsForUser(user.userId()));
  }

  /**
   * Computes a non-persistent live design preview from candidate shed parameters.
   *
   * <p>Validates the {@link ProjectPreviewRequest} and delegates to {@link
   * ProjectService#previewProject(ProjectPreviewRequest)}, which runs the deterministic base plan
   * generator without saving any database entities and returns the preview with HTTP 200 OK.
   *
   * @param request the validated preview request containing candidate shed dimensions and options
   * @return a {@code ResponseEntity} containing the computed {@link ProjectPreviewDto}
   */
  @PostMapping("/preview")
  public ResponseEntity<ProjectPreviewDto> previewProject(
      @Valid @RequestBody ProjectPreviewRequest request) {
    return ResponseEntity.ok(projectService.previewProject(request));
  }

  /**
   * Creates and persists a new shed project with a generated starter build plan.
   *
   * <p>Validates the {@link CreateProjectRequest} and delegates to {@link
   * ProjectService#createProject(String, CreateProjectRequest)} with {@code user.userId()}, which
   * validates manual openings, populates parameters, materials, build stages, diagrams, and SVGs,
   * persists the project, and returns HTTP 201 Created.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param request the validated creation request containing name, description, and parameters
   * @return a {@code ResponseEntity} with status 201 Created and the created {@link
   *     ProjectDetailDto}
   */
  @PostMapping
  public ResponseEntity<ProjectDetailDto> createProject(
      @AuthenticationPrincipal AuthenticatedUser user,
      @Valid @RequestBody CreateProjectRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED)
        .body(projectService.createProject(user.userId(), request));
  }

  /**
   * Retrieves the full details of a single shed project owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectService#getProjectForUser(UUID, String)} with the project ID and
   * {@code user.userId()} to enforce ownership, load completed checklist state, and return the
   * assembled {@link ProjectDetailDto} with HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link ProjectDetailDto}
   */
  @GetMapping("/{id}")
  public ResponseEntity<ProjectDetailDto> getProject(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return ResponseEntity.ok(projectService.getProjectForUser(id, user.userId()));
  }

  /**
   * Updates an existing owned shed project and regenerates its derived build plan.
   *
   * <p>Validates the {@link CreateProjectRequest} and delegates to {@link
   * ProjectService#updateProject(UUID, String, CreateProjectRequest)} with the project ID and
   * {@code user.userId()}, recalculating materials, stages, diagrams, and SVGs, purging stale
   * cached AI artifacts when physical parameters change, and returning HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request the validated update request containing new metadata and design parameters
   * @return a {@code ResponseEntity} containing the updated {@link ProjectDetailDto}
   */
  @PutMapping("/{id}")
  public ResponseEntity<ProjectDetailDto> updateProject(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody CreateProjectRequest request) {
    return ResponseEntity.ok(projectService.updateProject(id, user.userId(), request));
  }

  /**
   * Toggles the completion state of a DIY checklist item on an owned shed project.
   *
   * <p>Validates the {@link UpdateChecklistItemRequest} and delegates to {@link
   * ProjectService#updateChecklistItem(UUID, String, UpdateChecklistItemRequest)}, persisting or
   * deleting the checklist state row for {@code user.userId()} and returning the recalculated
   * {@link DiyChecklistDto} with HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request the validated checklist item key and target completion flag
   * @return a {@code ResponseEntity} containing the updated {@link DiyChecklistDto}
   */
  @PutMapping("/{id}/checklist")
  public ResponseEntity<DiyChecklistDto> updateChecklistItem(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody UpdateChecklistItemRequest request) {
    return ResponseEntity.ok(projectService.updateChecklistItem(id, user.userId(), request));
  }
}
