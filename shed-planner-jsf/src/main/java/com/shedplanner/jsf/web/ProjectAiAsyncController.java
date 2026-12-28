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

/** Non-blocking async endpoints for concept visuals, live UK price checks, and build coach Q&A. */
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
    GenerateVisualRequest cleanReq = new GenerateVisualRequest(note, ratio);
    AiJobStatusDto job =
        jobTracker.submit(
            parsedId,
            username,
            JOB_VISUAL,
            () -> geminiServiceClient.generateProjectVisual(token, parsedId, cleanReq));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  @DeleteMapping("/visual")
  public ResponseEntity<Object> deleteVisual(@PathVariable String projectId) {
    return executeDelete(
        projectId,
        token -> geminiServiceClient.deleteProjectVisual(token, parseProjectId(projectId)));
  }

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

  @DeleteMapping("/price-check")
  public ResponseEntity<Object> deletePriceCheck(@PathVariable String projectId) {
    return executeDelete(
        projectId,
        token -> geminiServiceClient.deleteProjectPriceCheck(token, parseProjectId(projectId)));
  }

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
    CoachQuestionRequest cleanReq = new CoachQuestionRequest(trimmed);
    AiJobStatusDto job =
        jobTracker.submit(
            parsedId,
            username,
            JOB_COACH,
            () -> projectCoachClient.askQuestion(token, parsedId, cleanReq));
    return ResponseEntity.status(HttpStatus.ACCEPTED).body(job);
  }

  @DeleteMapping("/coach")
  public ResponseEntity<Object> clearCoach(@PathVariable String projectId) {
    return executeDelete(
        projectId, token -> projectCoachClient.clearConversation(token, parseProjectId(projectId)));
  }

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

  private UUID parseProjectId(String raw) {
    return VisualGallerySupport.parseProjectIdOrNull(raw);
  }

  private ResponseEntity<Object> unauthorized() {
    return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
        .body(Map.of("message", "Authentication required"));
  }

  private ResponseEntity<Object> badRequest(String message) {
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("message", message));
  }
}
