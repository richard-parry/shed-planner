package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.GenerateVisualRequest;
import com.shedplanner.planner.dto.GenerateVisualViewRequest;
import com.shedplanner.planner.dto.ProjectVisualDto;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectVisualService;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{id}/visual")
@RequiredArgsConstructor
public class ProjectVisualController {

  private final ProjectVisualService projectVisualService;

  /**
   * Retrieves the stored AI concept visual for a shed project owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectVisualService#getVisualForUser(UUID, String)} with the project ID
   * and {@code user.userId()} to verify ownership and map the stored image views, returning HTTP
   * 200 OK when present or HTTP 204 No Content if none has been generated.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link ProjectVisualDto}, or an empty 204 No
   *     Content response if no visual is stored
   */
  @GetMapping
  public ResponseEntity<ProjectVisualDto> getVisual(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectVisualService
        .getVisualForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Generates and persists AI concept visual images for an owned shed project.
   *
   * <p>Defaults a {@code null} request body to {@code new GenerateVisualRequest("", "16:9")} and
   * delegates to {@link ProjectVisualService#generateVisualForUser(UUID, String,
   * GenerateVisualRequest)}, which resolves the active image provider (Gemini or LocalAI),
   * generates the visual views, persists them, and returns HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request optional validated request specifying a garden setting note and aspect ratio;
   *     defaults to {@code ""} and {@code "16:9"} when {@code null}
   * @return a {@code ResponseEntity} containing the generated {@link ProjectVisualDto}
   */
  @PostMapping
  public ResponseEntity<ProjectVisualDto> generateVisual(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) GenerateVisualRequest request) {
    GenerateVisualRequest effective =
        request == null ? new GenerateVisualRequest("", "16:9") : request;
    return ResponseEntity.ok(
        projectVisualService.generateVisualForUser(id, user.userId(), effective));
  }

  /**
   * Generates and upserts a single AI concept visual view for an owned shed project.
   *
   * <p>Supports sequential per-view generation so LocalAI requests do not time out in a single
   * multi-image call while reusing the same deterministic seed across views.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param viewKey canonical view key identifier
   * @param request optional validated per-view request specifying setting note, aspect ratio, seed,
   *     and reset flag
   * @return a {@code ResponseEntity} containing the updated {@link ProjectVisualDto}
   */
  @PostMapping("/views/{viewKey}")
  public ResponseEntity<ProjectVisualDto> generateVisualView(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @PathVariable String viewKey,
      @Valid @RequestBody(required = false) GenerateVisualViewRequest request) {
    GenerateVisualViewRequest effective =
        request == null ? new GenerateVisualViewRequest("", "16:9", null, false) : request;
    return ResponseEntity.ok(
        projectVisualService.generateVisualViewForUser(id, user.userId(), viewKey, effective));
  }

  /**
   * Deletes the stored AI concept visual for a shed project owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectVisualService#deleteVisualForUser(UUID, String)} with the project
   * ID and {@code user.userId()} to verify ownership and remove the persisted visual entity and its
   * child views, returning HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping
  public ResponseEntity<Void> deleteVisual(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectVisualService.deleteVisualForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
