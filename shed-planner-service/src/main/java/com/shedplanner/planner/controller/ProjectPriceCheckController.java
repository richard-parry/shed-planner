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

  /**
   * Retrieves the stored live material price check report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectPriceCheckService#getPriceCheckForUser(UUID, String)} with the
   * project ID and {@code user.userId()} to verify ownership and deserialize the cached comparison,
   * returning HTTP 200 OK when found or HTTP 204 No Content when none exists.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link ProjectPriceCheckDto}, or an empty 204
   *     No Content response if no price check is stored
   */
  @GetMapping
  public ResponseEntity<ProjectPriceCheckDto> getPriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return projectPriceCheckService
        .getPriceCheckForUser(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Executes a live material price check for an owned shed project and persists the results.
   *
   * <p>Defaults a {@code null} request body to {@code new CheckPricesRequest("UK")} and delegates
   * to {@link ProjectPriceCheckService#runPriceCheckForUser(UUID, String, CheckPricesRequest)},
   * which queries Gemini grounded price search using the user's API key, saves the comparison, and
   * returns HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request optional validated request specifying the pricing region; defaults to {@code
   *     "UK"} when {@code null}
   * @return a {@code ResponseEntity} containing the persisted {@link ProjectPriceCheckDto}
   */
  @PostMapping
  public ResponseEntity<ProjectPriceCheckDto> runPriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) CheckPricesRequest request) {
    CheckPricesRequest effective = request == null ? new CheckPricesRequest("UK") : request;
    return ResponseEntity.ok(
        projectPriceCheckService.runPriceCheckForUser(id, user.userId(), effective));
  }

  /**
   * Deletes the stored material price check report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectPriceCheckService#deletePriceCheckForUser(UUID, String)} with the
   * project ID and {@code user.userId()} to enforce ownership and remove any cached price check
   * row, returning HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping
  public ResponseEntity<Void> deletePriceCheck(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    projectPriceCheckService.deletePriceCheckForUser(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
