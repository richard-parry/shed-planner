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

  @GetMapping
  public ResponseEntity<ProjectCoachConversationDto> getConversation(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectCoachService
        .getConversationForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @PostMapping
  public ResponseEntity<ProjectCoachConversationDto> askQuestion(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody CoachQuestionRequest request) {
    return ResponseEntity.ok(projectCoachService.askQuestionForUser(id, user.userId(), request));
  }

  @DeleteMapping
  public ResponseEntity<Void> clearConversation(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectCoachService.clearConversationForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
