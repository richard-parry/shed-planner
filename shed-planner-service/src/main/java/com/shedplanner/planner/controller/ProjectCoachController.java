package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.CoachQuestionRequest;
import com.shedplanner.planner.dto.ProjectCoachConversationDto;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectCoachService;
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
@RequestMapping("/api/projects/{id}/coach")
@RequiredArgsConstructor
public class ProjectCoachController {

  private final ProjectCoachService projectCoachService;

  /**
   * Retrieves the persisted AI build coach conversation for a shed project owned by the caller.
   *
   * <p>Delegates to {@link ProjectCoachService#getConversationForUser(UUID, String)} with the
   * project ID and {@code user.userId()} to enforce ownership and deserialize the stored message
   * history, returning HTTP 200 OK if a session exists or HTTP 204 No Content otherwise.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link ProjectCoachConversationDto}, or an
   *     empty 204 No Content response when no conversation has been started
   */
  @GetMapping
  public ResponseEntity<ProjectCoachConversationDto> getConversation(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectCoachService
        .getConversationForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Submits a user question to the AI build coach for a shed project and returns the updated
   * thread.
   *
   * <p>Validates the {@link CoachQuestionRequest} payload and delegates to {@link
   * ProjectCoachService#askQuestionForUser(UUID, String, CoachQuestionRequest)}, which resolves the
   * configured AI provider (Gemini or LocalAI), sends the turn with project context and history,
   * persists the updated session, and returns HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request the validated question request containing the user's prompt
   * @return a {@code ResponseEntity} containing the updated {@link ProjectCoachConversationDto}
   */
  @PostMapping
  public ResponseEntity<ProjectCoachConversationDto> askQuestion(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody CoachQuestionRequest request) {
    return ResponseEntity.ok(projectCoachService.askQuestionForUser(id, user.userId(), request));
  }

  /**
   * Clears the saved AI build coach conversation history for a shed project owned by the caller.
   *
   * <p>Delegates to {@link ProjectCoachService#clearConversationForUser(UUID, String)} with the
   * project ID and {@code user.userId()} to verify ownership and delete any stored session row,
   * returning HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping
  public ResponseEntity<Void> clearConversation(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectCoachService.clearConversationForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
