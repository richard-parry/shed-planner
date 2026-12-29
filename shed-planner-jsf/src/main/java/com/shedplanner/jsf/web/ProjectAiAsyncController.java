package com.shedplanner.jsf.web;

import com.shedplanner.jsf.client.GeminiServiceClient;
import com.shedplanner.jsf.client.ProjectCoachClient;
import com.shedplanner.jsf.client.RemoteServiceException;
import com.shedplanner.jsf.dto.AiJobStatusDto;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Non-blocking async endpoints for concept visuals, live UK price checks, and build coach Q&amp;A.
 */
@RestController
@RequestMapping("/projects/{projectId}/ai")
@RequiredArgsConstructor
@SuppressWarnings("PMD.TooManyMethods")
public class ProjectAiAsyncController {

  static final String JOB_VISUAL = "visual";
  static final String JOB_PRICE_CHECK = "price-check";
  static final String JOB_COACH = "coach";
  private static final String INVALID_PROJECT_ID = "Invalid project identifier";

  private final GeminiServiceClient geminiServiceClient;
  private final ProjectCoachClient projectCoachClient;
  private final UserSessionBean userSession;
  private final AiAsyncJobTracker jobTracker;

  /**
   * Starts an asynchronous AI concept visual generation job for the specified project. Used by the
   * project plan UI to trigger image generation without blocking the HTTP request thread.
   *
   * <p>Verifies that the user session is authenticated and that {@code projectId} is a valid UUID,
   * normalizes optional {@code settingNote} (defaulting to an empty string) and {@code aspectRatio}
   * (defaulting to {@code "16:9"}) fields, and submits a {@link #JOB_VISUAL} task to {@code
   * jobTracker} that invokes {@code geminiServiceClient.generateProjectVisual} with the user's
   * bearer token.
   *
   * @param projectId path variable containing the target project UUID string
   * @param request optional visual generation settings including setting note and aspect ratio
   * @return {@code 202 Accepted} with the created {@code AiJobStatusDto}, {@code 401 Unauthorized}
   *     if not logged in, or {@code 400 Bad Request} if {@code projectId} is invalid
   */
  @PostMapping("/visual")
  public ResponseEntity<Object> startVisualGeneration(
      @PathVariable String projectId,
      @RequestBody(required = false) GenerateVisualRequest request) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return badRequest(INVALID_PROJECT_ID);
    }
    String token = userSession.getToken();
    String username = userSession.getUsername();
    String note =
        request == null || request.settingNote() == null ? "" : request.settingNote().trim();
    String ratio =
        request == null || request.aspectRatio() == null || request.aspectRatio().isBlank()
            ? "16:9"
            : request.aspectRatio().trim();
    String override = request == null ? null : request.providerOverride();
    GenerateVisualRequest cleanReq = new GenerateVisualRequest(note, ratio, override);
    AiJobStatusDto job =
        jobTracker.submitWithProgress(
            parsedId,
            username,
            JOB_VISUAL,
            progress ->
                VisualGallerySupport.generateProjectVisual(
                    geminiServiceClient, token, parsedId, cleanReq, progress::accept));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  /**
   * Deletes the stored AI-generated concept visual for the specified project. Called when the user
   * removes or resets the generated visual from the project plan page.
   *
   * <p>Delegates to {@link #executeDelete(String, java.util.function.Consumer)} to enforce session
   * authentication and UUID validation before calling {@code
   * geminiServiceClient.deleteProjectVisual}.
   *
   * @param projectId path variable containing the target project UUID string
   * @return {@code 204 No Content} on success, or an error response for authentication, validation,
   *     or remote service failures
   */
  @DeleteMapping("/visual")
  public ResponseEntity<Object> deleteVisual(@PathVariable String projectId) {
    return executeDelete(
        projectId,
        token -> geminiServiceClient.deleteProjectVisual(token, parseProjectId(projectId)));
  }

  /**
   * Starts an asynchronous AI live price-check job for the specified project's materials. Used by
   * the project plan UI to refresh UK supplier pricing estimates in the background.
   *
   * <p>Validates the active user session and {@code projectId} UUID, defaults blank or missing
   * {@code region} values to {@code "UK"}, and submits a {@link #JOB_PRICE_CHECK} task to {@code
   * jobTracker} that calls {@code geminiServiceClient.runProjectPriceCheck}.
   *
   * @param projectId path variable containing the target project UUID string
   * @param request optional price-check parameters specifying the target region
   * @return {@code 202 Accepted} with the queued {@code AiJobStatusDto}, {@code 401 Unauthorized}
   *     if not logged in, or {@code 400 Bad Request} if {@code projectId} is invalid
   */
  @PostMapping("/price-check")
  public ResponseEntity<Object> startPriceCheck(
      @PathVariable String projectId, @RequestBody(required = false) CheckPricesRequest request) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return badRequest(INVALID_PROJECT_ID);
    }
    String token = userSession.getToken();
    String username = userSession.getUsername();
    String region =
        request == null || request.region() == null || request.region().isBlank()
            ? "UK"
            : request.region().trim();
    CheckPricesRequest cleanReq = new CheckPricesRequest(region);
    AiJobStatusDto job =
        jobTracker.submit(
            parsedId,
            username,
            JOB_PRICE_CHECK,
            () -> geminiServiceClient.runProjectPriceCheck(token, parsedId, cleanReq));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  /**
   * Deletes cached AI live price-check results for the specified project. Called when the user
   * clears existing price-check data from the project plan view.
   *
   * <p>Delegates to {@link #executeDelete(String, java.util.function.Consumer)} to validate
   * authentication and the project UUID, then calls {@code
   * geminiServiceClient.deleteProjectPriceCheck}.
   *
   * @param projectId path variable containing the target project UUID string
   * @return {@code 204 No Content} on success, or an error response for authentication, validation,
   *     or remote service failures
   */
  @DeleteMapping("/price-check")
  public ResponseEntity<Object> deletePriceCheck(@PathVariable String projectId) {
    return executeDelete(
        projectId,
        token -> geminiServiceClient.deleteProjectPriceCheck(token, parseProjectId(projectId)));
  }

  /**
   * Starts an asynchronous AI build coach Q&amp;A job for the specified project. Used by the
   * interactive coach widget so long-running LLM responses can be polled without timing out.
   *
   * <p>Checks user authentication and parses {@code projectId}, trims and validates that {@code
   * request.question()} is non-empty, and submits a {@link #JOB_COACH} task to {@code jobTracker}
   * calling {@code projectCoachClient.askQuestion}.
   *
   * @param projectId path variable containing the target project UUID string
   * @param request request payload carrying the user's question for the build coach
   * @return {@code 202 Accepted} with the created {@code AiJobStatusDto}, {@code 401 Unauthorized}
   *     if not logged in, or {@code 400 Bad Request} if {@code projectId} is invalid or the
   *     question is blank
   */
  @PostMapping("/coach")
  public ResponseEntity<Object> startCoachQuestion(
      @PathVariable String projectId, @RequestBody(required = false) CoachQuestionRequest request) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return badRequest(INVALID_PROJECT_ID);
    }
    String trimmed = request == null || request.question() == null ? "" : request.question().trim();
    if (trimmed.isEmpty()) {
      return badRequest("Please enter a question for the build coach.");
    }
    String token = userSession.getToken();
    String username = userSession.getUsername();
    String override = request == null ? null : request.providerOverride();
    CoachQuestionRequest cleanReq = new CoachQuestionRequest(trimmed, override);
    AiJobStatusDto job =
        jobTracker.submit(
            parsedId,
            username,
            JOB_COACH,
            () -> projectCoachClient.askQuestion(token, parsedId, cleanReq));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  /**
   * Clears the AI build coach conversation history for the specified project. Invoked when the user
   * resets the coach thread in the project plan UI.
   *
   * <p>Delegates to {@link #executeDelete(String, java.util.function.Consumer)} to verify the
   * session and project UUID before invoking {@code projectCoachClient.clearConversation}.
   *
   * @param projectId path variable containing the target project UUID string
   * @return {@code 204 No Content} on success, or an error response for authentication, validation,
   *     or remote service failures
   */
  @DeleteMapping("/coach")
  public ResponseEntity<Object> clearCoach(@PathVariable String projectId) {
    return executeDelete(
        projectId, token -> projectCoachClient.clearConversation(token, parseProjectId(projectId)));
  }

  /**
   * Polls the current status of a previously submitted asynchronous AI job for the current user.
   * Used by client-side polling scripts to wait for visual, price-check, or coach completion.
   *
   * <p>Verifies authentication and parses {@code projectId}, then queries {@code
   * jobTracker.findForUser} scoped to the project UUID, authenticated username, and {@code jobId}.
   *
   * @param projectId path variable containing the target project UUID string
   * @param jobId path variable containing the tracked asynchronous job identifier
   * @return {@code 200 OK} with the {@code AiJobStatusDto} if found, {@code 404 Not Found} if
   *     missing or owned by another user, {@code 401 Unauthorized} if unauthenticated, or {@code
   *     400 Bad Request} if {@code projectId} is invalid
   */
  @GetMapping("/jobs/{jobId}")
  public ResponseEntity<Object> getJobStatus(
      @PathVariable String projectId, @PathVariable String jobId) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return badRequest(INVALID_PROJECT_ID);
    }
    Optional<AiJobStatusDto> found =
        jobTracker.findForUser(parsedId, userSession.getUsername(), jobId);
    return found
        .<ResponseEntity<Object>>map(ResponseEntity::ok)
        .orElseGet(() -> ResponseEntity.notFound().build());
  }

  /**
   * Shared helper that executes an authenticated remote delete operation scoped to a project.
   * Centralizes session checks, UUID validation, and {@code RemoteServiceException} HTTP status
   * mapping for all AI delete endpoints.
   *
   * <p>Returns {@code 401} if the user is not logged in or {@code 400} if {@code projectId} is
   * invalid; otherwise invokes {@code action} with the session token and returns {@code 204 No
   * Content}, translating any {@code RemoteServiceException} to its resolved HTTP status (falling
   * back to {@code 502 Bad Gateway}) with a JSON error message body.
   *
   * @param projectId raw project identifier string to validate
   * @param action callback accepting the user's bearer token to perform the remote delete
   * @return HTTP response entity reflecting the outcome of the delete operation
   */
  private ResponseEntity<Object> executeDelete(
      String projectId, java.util.function.Consumer<String> action) {
    if (!userSession.isLoggedIn()) {
      return unauthorized();
    }
    UUID parsedId = parseProjectId(projectId);
    if (parsedId == null) {
      return badRequest(INVALID_PROJECT_ID);
    }
    try {
      action.accept(userSession.getToken());
      return ResponseEntity.noContent().build();
    } catch (RemoteServiceException ex) {
      HttpStatus status = HttpStatus.resolve(ex.getStatusCode());
      HttpStatus effective = status == null ? HttpStatus.BAD_GATEWAY : status;
      String msg = ex.getMessage() == null ? "AI operation failed" : ex.getMessage();
      return ResponseEntity.status(effective).body(Map.of("message", msg));
    }
  }

  /**
   * Parses a raw project identifier string into a {@link UUID}. Used across async AI endpoints to
   * validate path variables consistently.
   *
   * <p>Delegates to {@code VisualGallerySupport.parseProjectIdOrNull(raw)} and returns {@code null}
   * for blank or malformed strings.
   *
   * @param raw raw project ID string from the request path
   * @return parsed {@link UUID}, or {@code null} if invalid
   */
  private UUID parseProjectId(String raw) {
    return VisualGallerySupport.parseProjectIdOrNull(raw);
  }

  /**
   * Builds a standardized {@code 401 Unauthorized} JSON error response. Used whenever an endpoint
   * is invoked without an authenticated user session.
   *
   * <p>Creates a {@link ResponseEntity} with status {@code HttpStatus.UNAUTHORIZED} and a map body
   * containing {@code "message": "Authentication required"}.
   *
   * @return {@code 401 Unauthorized} response entity with an error message payload
   */
  private ResponseEntity<Object> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of("message", "Authentication required"));
  }

  /**
   * Builds a standardized {@code 400 Bad Request} JSON error response with the supplied reason.
   * Used when path parameters or request payloads fail validation.
   *
   * <p>Creates a {@link ResponseEntity} with status {@code HttpStatus.BAD_REQUEST} and a single
   * {@code "message"} entry in the JSON body.
   *
   * @param message human-readable validation failure description
   * @return {@code 400 Bad Request} response entity containing the error message
   */
  private ResponseEntity<Object> badRequest(String message) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", message));
  }
}
