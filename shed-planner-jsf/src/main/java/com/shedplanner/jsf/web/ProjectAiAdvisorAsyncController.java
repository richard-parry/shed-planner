package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.ProjectAiAdvisorClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import com.shedplanner.jsf.dto.DesignAuditRequest;
import com.shedplanner.jsf.dto.MaterialSubstitutionRequest;
import com.shedplanner.jsf.dto.PlanningExplainerRequest;
import com.shedplanner.jsf.dto.WeekendScheduleRequest;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Non-blocking async endpoints for the four dual-provider AI advisor reports. */
@RestController
@RequestMapping("/projects/{projectId}/ai")
@RequiredArgsConstructor
@SuppressWarnings("PMD.TooManyMethods")
public class ProjectAiAdvisorAsyncController {

  static final String JOB_DESIGN_AUDIT = "design-audit";
  static final String JOB_SUBSTITUTIONS = "substitutions";
  static final String JOB_SCHEDULE = "schedule";
  static final String JOB_PLANNING_EXPLAINER = "planning-explainer";
  private static final String INVALID_PROJECT_ID = "Invalid project identifier";
  private static final String MESSAGE_KEY = "message";

  private final ProjectAiAdvisorClient advisorClient;
  private final UserSessionBean userSession;
  private final AiAsyncJobTracker jobTracker;

  /**
   * Starts an asynchronous AI design audit job for the specified project.
   *
   * <p>Handles {@code POST /projects/{projectId}/ai/design-audit} by delegating to {@code
   * submitJob} with job type {@code JOB_DESIGN_AUDIT} and a task calling {@code
   * ProjectAiAdvisorClient.runDesignAudit(String, UUID)}.
   *
   * @param projectId raw project UUID path parameter
   * @return HTTP 202 with {@code AiJobStatusDto} on acceptance, or HTTP 400/401 on invalid input or
   *     missing authentication
   */
  @PostMapping("/design-audit")
  public ResponseEntity<Object> startDesignAudit(
      @PathVariable String projectId, @RequestBody(required = false) DesignAuditRequest request) {
    String override = request == null ? null : request.providerOverride();
    return submitJob(
        projectId,
        JOB_DESIGN_AUDIT,
        (token, id) ->
            () ->
                override == null
                    ? advisorClient.runDesignAudit(token, id)
                    : advisorClient.runDesignAudit(token, id, override));
  }

  /**
   * Deletes the stored AI design audit report for the specified project.
   *
   * <p>Handles {@code DELETE /projects/{projectId}/ai/design-audit} by delegating to {@code
   * executeDelete} and invoking {@code ProjectAiAdvisorClient.deleteDesignAudit(String, UUID)} with
   * the session token.
   *
   * @param projectId raw project UUID path parameter
   * @return HTTP 204 on success, or an error response when unauthenticated, invalid, or rejected
   *     upstream
   */
  @DeleteMapping("/design-audit")
  public ResponseEntity<Object> deleteDesignAudit(@PathVariable String projectId) {
    return executeDelete(
        projectId, id -> advisorClient.deleteDesignAudit(userSession.getToken(), id));
  }

  /**
   * Starts an asynchronous AI material substitution job for the specified project.
   *
   * <p>Handles {@code POST /projects/{projectId}/ai/substitutions}. Defaults a {@code null} request
   * body to {@code new MaterialSubstitutionRequest("BALANCED")} and queues the job via {@code
   * submitJob} calling {@code ProjectAiAdvisorClient.runMaterialSubstitutions}.
   *
   * @param projectId raw project UUID path parameter
   * @param request optional substitution preferences payload
   * @return HTTP 202 with {@code AiJobStatusDto} on acceptance, or HTTP 400/401 on failure
   */
  @PostMapping("/substitutions")
  public ResponseEntity<Object> startSubstitutions(
      @PathVariable String projectId,
      @RequestBody(required = false) MaterialSubstitutionRequest request) {
    MaterialSubstitutionRequest cleanReq =
        request == null ? new MaterialSubstitutionRequest("BALANCED") : request;
    return submitJob(
        projectId,
        JOB_SUBSTITUTIONS,
        (token, id) -> () -> advisorClient.runMaterialSubstitutions(token, id, cleanReq));
  }

  /**
   * Deletes the stored material substitution report for the specified project.
   *
   * <p>Handles {@code DELETE /projects/{projectId}/ai/substitutions} by delegating to {@code
   * executeDelete} and invoking {@code ProjectAiAdvisorClient.deleteMaterialSubstitutions}.
   *
   * @param projectId raw project UUID path parameter
   * @return HTTP 204 on success, or an error response on failure
   */
  @DeleteMapping("/substitutions")
  public ResponseEntity<Object> deleteSubstitutions(@PathVariable String projectId) {
    return executeDelete(
        projectId, id -> advisorClient.deleteMaterialSubstitutions(userSession.getToken(), id));
  }

  /**
   * Starts an asynchronous AI weekend build schedule generation job for the specified project.
   *
   * <p>Handles {@code POST /projects/{projectId}/ai/schedule}. Defaults a {@code null} request body
   * to {@code ("INTERMEDIATE", 1, 6, "STANDARD_DIY_POWER_TOOLS")} and queues the job via {@code
   * submitJob} calling {@code ProjectAiAdvisorClient.generateWeekendSchedule}.
   *
   * @param projectId raw project UUID path parameter
   * @param request optional builder skill, crew size, hours, and tool-level parameters
   * @return HTTP 202 with {@code AiJobStatusDto} on acceptance, or HTTP 400/401 on failure
   */
  @PostMapping("/schedule")
  public ResponseEntity<Object> startSchedule(
      @PathVariable String projectId,
      @RequestBody(required = false) WeekendScheduleRequest request) {
    WeekendScheduleRequest cleanReq =
        request == null
            ? new WeekendScheduleRequest("INTERMEDIATE", 1, 6, "STANDARD_DIY_POWER_TOOLS")
            : request;
    return submitJob(
        projectId,
        JOB_SCHEDULE,
        (token, id) -> () -> advisorClient.generateWeekendSchedule(token, id, cleanReq));
  }

  /**
   * Deletes the stored weekend build schedule report for the specified project.
   *
   * <p>Handles {@code DELETE /projects/{projectId}/ai/schedule} by delegating to {@code
   * executeDelete} and invoking {@code ProjectAiAdvisorClient.deleteWeekendSchedule}.
   *
   * @param projectId raw project UUID path parameter
   * @return HTTP 204 on success, or an error response on failure
   */
  @DeleteMapping("/schedule")
  public ResponseEntity<Object> deleteSchedule(@PathVariable String projectId) {
    return executeDelete(
        projectId, id -> advisorClient.deleteWeekendSchedule(userSession.getToken(), id));
  }

  /**
   * Starts an asynchronous AI planning and structural explainer job for the specified project.
   *
   * <p>Handles {@code POST /projects/{projectId}/ai/planning-explainer}. Defaults a {@code null}
   * request body to {@code new PlanningExplainerRequest("", "")} and queues the job via {@code
   * submitJob} calling {@code ProjectAiAdvisorClient.generatePlanningExplainer}.
   *
   * @param projectId raw project UUID path parameter
   * @param request optional neighbour name and planned start note payload
   * @return HTTP 202 with {@code AiJobStatusDto} on acceptance, or HTTP 400/401 on failure
   */
  @PostMapping("/planning-explainer")
  public ResponseEntity<Object> startPlanningExplainer(
      @PathVariable String projectId,
      @RequestBody(required = false) PlanningExplainerRequest request) {
    PlanningExplainerRequest cleanReq =
        request == null ? new PlanningExplainerRequest("", "") : request;
    return submitJob(
        projectId,
        JOB_PLANNING_EXPLAINER,
        (token, id) -> () -> advisorClient.generatePlanningExplainer(token, id, cleanReq));
  }

  /**
   * Deletes the stored planning and structural explainer report for the specified project.
   *
   * <p>Handles {@code DELETE /projects/{projectId}/ai/planning-explainer} by delegating to {@code
   * executeDelete} and invoking {@code ProjectAiAdvisorClient.deletePlanningExplainer}.
   *
   * @param projectId raw project UUID path parameter
   * @return HTTP 204 on success, or an error response on failure
   */
  @DeleteMapping("/planning-explainer")
  public ResponseEntity<Object> deletePlanningExplainer(@PathVariable String projectId) {
    return executeDelete(
        projectId, id -> advisorClient.deletePlanningExplainer(userSession.getToken(), id));
  }

  /**
   * Validates session authentication and project ID before submitting an async AI advisor job.
   *
   * <p>Returns HTTP 401 via {@code unauthorized()} if not logged in, or HTTP 400 when {@code
   * VisualGallerySupport.parseProjectIdOrNull(String)} returns {@code null}. Otherwise reads the
   * token and username from {@code UserSessionBean}, submits the supplier built by {@code
   * taskFactory} to {@code AiAsyncJobTracker}, and returns HTTP 202 Accepted with the created
   * {@code AiJobStatusDto}.
   *
   * @param projectId raw project identifier string
   * @param jobType logical job type identifier
   * @param taskFactory factory creating the remote call supplier from token and parsed UUID
   * @return HTTP 202 response containing {@code AiJobStatusDto}, or a 400/401 error response
   */
  private ResponseEntity<Object> submitJob(
      String projectId,
      String jobType,
      java.util.function.BiFunction<String, UUID, Supplier<Object>> taskFactory) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(projectId);
    if (parsedId == null) {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(Map.of(MESSAGE_KEY, INVALID_PROJECT_ID));
    }
    String token = userSession.getToken();
    String username = userSession.getUsername();
    AiJobStatusDto job =
        jobTracker.submit(parsedId, username, jobType, taskFactory.apply(token, parsedId));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  /**
   * Validates authentication and project ID before executing a report deletion call and mapping
   * remote errors.
   *
   * <p>Returns HTTP 401 when unauthenticated or HTTP 400 when {@code projectId} fails UUID parsing.
   * Executes {@code action} and returns HTTP 204 No Content on success, or catches {@code
   * RemoteServiceException} and maps its status code (falling back to 502 Bad Gateway if
   * unresolved) with a JSON error message body.
   *
   * @param projectId raw project identifier string
   * @param action consumer performing the remote deletion for the parsed project UUID
   * @return HTTP 204 on success, or an error response with a {@code message} field
   */
  private ResponseEntity<Object> executeDelete(String projectId, Consumer<UUID> action) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = VisualGallerySupport.parseProjectIdOrNull(projectId);
    if (parsedId == null) {
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .body(Map.of(MESSAGE_KEY, INVALID_PROJECT_ID));
    }
    try {
      action.accept(parsedId);
      return ResponseEntity.noContent().build();
    } catch (RemoteServiceException ex) {
      HttpStatus status = HttpStatus.resolve(ex.getStatusCode());
      HttpStatus effective = status == null ? HttpStatus.BAD_GATEWAY : status;
      String msg = ex.getMessage() == null ? "AI advisor operation failed" : ex.getMessage();
      return ResponseEntity.status(effective).body(Map.of(MESSAGE_KEY, msg));
    }
  }

  /**
   * Builds a standardized HTTP 401 Unauthorized JSON error response for AI advisor endpoints.
   *
   * <p>Returns {@code HttpStatus.UNAUTHORIZED} with a body map containing {@code "message":
   * "Authentication required"}.
   *
   * @return HTTP 401 response entity
   */
  private ResponseEntity<Object> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of(MESSAGE_KEY, "Authentication required"));
  }
}
