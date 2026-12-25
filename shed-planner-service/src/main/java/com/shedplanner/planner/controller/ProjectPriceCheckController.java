package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.CheckPricesRequest;
import com.shedplanner.planner.dto.ProjectPriceCheckDto;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectPriceCheckService;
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
@RequestMapping("/api/projects/{id}/price-check")
@RequiredArgsConstructor
public class ProjectPriceCheckController {

  private final ProjectPriceCheckService projectPriceCheckService;

  @GetMapping
  public ResponseEntity<ProjectPriceCheckDto> getPriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectPriceCheckService
        .getPriceCheckForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  @PostMapping
  public ResponseEntity<ProjectPriceCheckDto> runPriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) CheckPricesRequest request) {
    CheckPricesRequest effective = request == null ? new CheckPricesRequest("UK") : request;
    return ResponseEntity.ok(
        projectPriceCheckService.runPriceCheckForUser(id, user.userId(), effective));
  }

  @DeleteMapping
  public ResponseEntity<Void> deletePriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectPriceCheckService.deletePriceCheckForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
