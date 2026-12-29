package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.DesignAuditReportDto;
import com.shedplanner.planner.dto.DesignAuditRequest;
import com.shedplanner.planner.dto.MaterialSubstitutionReportDto;
import com.shedplanner.planner.dto.MaterialSubstitutionRequest;
import com.shedplanner.planner.dto.PlanningExplainerReportDto;
import com.shedplanner.planner.dto.PlanningExplainerRequest;
import com.shedplanner.planner.dto.WeekendScheduleReportDto;
import com.shedplanner.planner.dto.WeekendScheduleRequest;
import com.shedplanner.planner.security.AuthenticatedUser;
import com.shedplanner.planner.service.ProjectAiAdvisorService;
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
@RequestMapping("/api/projects/{id}/ai")
@RequiredArgsConstructor
public class ProjectAiAdvisorController {

  private final ProjectAiAdvisorService advisorService;

  /**
   * Retrieves the stored AI design audit report for a shed project owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#getDesignAudit(UUID, String)} using {@code
   * user.userId()} to verify project ownership and deserialize the cached report payload, returning
   * HTTP 200 OK with the report or HTTP 204 No Content when no audit has been generated yet.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link DesignAuditReportDto} with status 200,
   *     or an empty 204 No Content response if none exists
   */
  @GetMapping("/design-audit")
  public ResponseEntity<DesignAuditReportDto> getDesignAudit(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return advisorService
        .getDesignAudit(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Runs a new AI design audit for a shed project and persists the generated report.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#runDesignAudit(UUID, String)} with the project
   * ID and {@code user.userId()}, which builds the design prompt, invokes the configured AI text
   * router, stores the serialized report, and returns the result with HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the newly generated {@link DesignAuditReportDto}
   */
  @PostMapping("/design-audit")
  public ResponseEntity<DesignAuditReportDto> runDesignAudit(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) DesignAuditRequest request) {
    if (request == null || request.providerOverride() == null) {
      return ResponseEntity.ok(advisorService.runDesignAudit(id, user.userId()));
    }
    return ResponseEntity.ok(
        advisorService.runDesignAudit(id, user.userId(), request.providerOverride()));
  }

  /**
   * Deletes any saved AI design audit report for a shed project owned by the authenticated user.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#deleteDesignAudit(UUID, String)} with the
   * project ID and {@code user.userId()} to verify ownership and remove the persisted report row,
   * then returns HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping("/design-audit")
  public ResponseEntity<Void> deleteDesignAudit(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    advisorService.deleteDesignAudit(id, user.userId());
    return ResponseEntity.noContent().build();
  }

  /**
   * Retrieves the stored AI material substitution report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#getMaterialSubstitutions(UUID, String)} with the
   * project ID and {@code user.userId()} to load and deserialize the cached report, returning HTTP
   * 200 OK when present or HTTP 204 No Content otherwise.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link MaterialSubstitutionReportDto}, or an
   *     empty 204 No Content response if none exists
   */
  @GetMapping("/substitutions")
  public ResponseEntity<MaterialSubstitutionReportDto> getMaterialSubstitutions(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return advisorService
        .getMaterialSubstitutions(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Generates and persists AI-recommended material substitutions for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#runMaterialSubstitutions(UUID, String,
   * MaterialSubstitutionRequest)} with the optional optimization goal request, catalog context, and
   * {@code user.userId()}, returning the resulting report with HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request optional request body specifying the substitution optimization goal; may be
   *     {@code null}
   * @return a {@code ResponseEntity} containing the generated {@link MaterialSubstitutionReportDto}
   */
  @PostMapping("/substitutions")
  public ResponseEntity<MaterialSubstitutionReportDto> runMaterialSubstitutions(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) MaterialSubstitutionRequest request) {
    return ResponseEntity.ok(advisorService.runMaterialSubstitutions(id, user.userId(), request));
  }

  /**
   * Deletes the stored AI material substitution report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#deleteMaterialSubstitutions(UUID, String)} with
   * the project ID and {@code user.userId()} to enforce ownership and remove the saved report,
   * returning HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping("/substitutions")
  public ResponseEntity<Void> deleteMaterialSubstitutions(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    advisorService.deleteMaterialSubstitutions(id, user.userId());
    return ResponseEntity.noContent().build();
  }

  /**
   * Retrieves the cached AI weekend build schedule report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#getWeekendSchedule(UUID, String)} with the
   * project ID and {@code user.userId()}, returning HTTP 200 OK with the deserialized schedule if
   * stored or HTTP 204 No Content if none exists.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link WeekendScheduleReportDto}, or an empty
   *     204 No Content response if none exists
   */
  @GetMapping("/schedule")
  public ResponseEntity<WeekendScheduleReportDto> getWeekendSchedule(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return advisorService
        .getWeekendSchedule(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Generates and stores a weekend-by-weekend AI build schedule for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#generateWeekendSchedule(UUID, String,
   * WeekendScheduleRequest)} with the optional crew/hours constraints and {@code user.userId()},
   * normalizing inputs, calling the AI text router, persisting the report, and returning HTTP 200
   * OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request optional scheduling preferences such as helpers and hours per weekend; may be
   *     {@code null}
   * @return a {@code ResponseEntity} containing the generated {@link WeekendScheduleReportDto}
   */
  @PostMapping("/schedule")
  public ResponseEntity<WeekendScheduleReportDto> generateWeekendSchedule(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) WeekendScheduleRequest request) {
    return ResponseEntity.ok(advisorService.generateWeekendSchedule(id, user.userId(), request));
  }

  /**
   * Deletes the stored AI weekend build schedule report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#deleteWeekendSchedule(UUID, String)} with the
   * project ID and {@code user.userId()} to verify ownership and delete the report row, returning
   * HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping("/schedule")
  public ResponseEntity<Void> deleteWeekendSchedule(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    advisorService.deleteWeekendSchedule(id, user.userId());
    return ResponseEntity.noContent().build();
  }

  /**
   * Retrieves the stored AI UK planning permission explainer report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#getPlanningExplainer(UUID, String)} with the
   * project ID and {@code user.userId()}, returning HTTP 200 OK when a report exists or HTTP 204 No
   * Content when none has been generated.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return a {@code ResponseEntity} containing the {@link PlanningExplainerReportDto}, or an empty
   *     204 No Content response if none exists
   */
  @GetMapping("/planning-explainer")
  public ResponseEntity<PlanningExplainerReportDto> getPlanningExplainer(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    return advisorService
        .getPlanningExplainer(id, user.userId())
        .map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.noContent().build());
  }

  /**
   * Generates and persists an AI planning permission explainer report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#generatePlanningExplainer(UUID, String,
   * PlanningExplainerRequest)} with the optional site-context request and {@code user.userId()},
   * invoking the AI text router, saving the report, and returning HTTP 200 OK.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @param request optional site and planning question details; may be {@code null}
   * @return a {@code ResponseEntity} containing the generated {@link PlanningExplainerReportDto}
   */
  @PostMapping("/planning-explainer")
  public ResponseEntity<PlanningExplainerReportDto> generatePlanningExplainer(
      @AuthenticationPrincipal AuthenticatedUser user,
      @PathVariable UUID id,
      @Valid @RequestBody(required = false) PlanningExplainerRequest request) {
    return ResponseEntity.ok(advisorService.generatePlanningExplainer(id, user.userId(), request));
  }

  /**
   * Deletes the stored AI planning permission explainer report for an owned shed project.
   *
   * <p>Delegates to {@link ProjectAiAdvisorService#deletePlanningExplainer(UUID, String)} with the
   * project ID and {@code user.userId()} to verify ownership and remove the persisted report row,
   * returning HTTP 204 No Content.
   *
   * @param user the authenticated user principal extracted from the security context
   * @param id the unique identifier of the shed project
   * @return an empty {@code ResponseEntity} with status 204 No Content
   */
  @DeleteMapping("/planning-explainer")
  public ResponseEntity<Void> deletePlanningExplainer(
      @AuthenticationPrincipal AuthenticatedUser user, @PathVariable UUID id) {
    advisorService.deletePlanningExplainer(id, user.userId());
    return ResponseEntity.noContent().build();
  }
}
