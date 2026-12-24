package com.shedplanner.service.controller;

import com.shedplanner.service.dto.GenerateVisualRequest;
import com.shedplanner.service.dto.ProjectVisualDto;
import com.shedplanner.service.security.AuthenticatedUser;
import com.shedplanner.service.service.ProjectVisualService;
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

  @GetMapping
  public ResponseEntity<ProjectVisualDto> getVisual(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectVisualService
        .getVisualForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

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

  @DeleteMapping
  public ResponseEntity<Void> deleteVisual(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectVisualService.deleteVisualForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
