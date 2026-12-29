package com.shedplanner.jsf.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.DesignAuditReportDto;
import com.shedplanner.jsf.dto.DesignAuditRequest;
import com.shedplanner.jsf.dto.MaterialSubstitutionReportDto;
import com.shedplanner.jsf.dto.MaterialSubstitutionRequest;
import com.shedplanner.jsf.dto.PlanningExplainerReportDto;
import com.shedplanner.jsf.dto.PlanningExplainerRequest;
import com.shedplanner.jsf.dto.WeekendScheduleReportDto;
import com.shedplanner.jsf.dto.WeekendScheduleRequest;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/** REST client for dual-provider AI advisor endpoints on {@code shed-planner-service}. */
@Component
@SuppressWarnings("PMD.TooManyMethods")
public class ProjectAiAdvisorClient {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final String SERVICE_UNAVAILABLE = "Planner service unavailable";
  private static final String AUDIT_PATH = "/api/projects/{id}/ai/design-audit";
  private static final String SUBSTITUTIONS_PATH = "/api/projects/{id}/ai/substitutions";
  private static final String SCHEDULE_PATH = "/api/projects/{id}/ai/schedule";
  private static final String EXPLAINER_PATH = "/api/projects/{id}/ai/planning-explainer";

  private final RestClient plannerRestClient;
  private final ObjectMapper objectMapper;

  public ProjectAiAdvisorClient(
      @Qualifier("plannerRestClient") RestClient plannerRestClient, ObjectMapper objectMapper) {
    this.plannerRestClient = plannerRestClient;
    this.objectMapper = objectMapper;
  }

  /**
   * Loads the saved AI design audit report for a shed project if available.
   *
   * <p>Delegates to {@code getOptional} targeting {@code /api/projects/{id}/ai/design-audit}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link DesignAuditReportDto}, or empty if none exists
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public Optional<DesignAuditReportDto> getDesignAudit(String token, UUID projectId) {
    return getOptional(
        token, projectId, AUDIT_PATH, DesignAuditReportDto.class, "Unable to load design audit");
  }

  /**
   * Triggers generation of a new AI design audit report for the specified project.
   *
   * <p>Delegates to {@code postEmpty} targeting {@code /api/projects/{id}/ai/design-audit}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return newly generated {@link DesignAuditReportDto}
   * @throws RemoteServiceException if audit generation fails or the planner service is unreachable
   */
  public DesignAuditReportDto runDesignAudit(String token, UUID projectId) {
    return postEmpty(
        token, projectId, AUDIT_PATH, DesignAuditReportDto.class, "Unable to run design audit");
  }

  /**
   * Triggers generation of a new AI design audit report with an optional per-request provider
   * override.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param providerOverride optional override ({@code GEMINI}, {@code LOCALAI}, or {@code AUTO})
   * @return newly generated {@link DesignAuditReportDto}
   * @throws RemoteServiceException if audit generation fails or the planner service is unreachable
   */
  public DesignAuditReportDto runDesignAudit(
      String token, UUID projectId, String providerOverride) {
    if (providerOverride == null || providerOverride.isBlank()) {
      return runDesignAudit(token, projectId);
    }
    return postBody(
        token,
        projectId,
        AUDIT_PATH,
        new DesignAuditRequest(providerOverride),
        DesignAuditReportDto.class,
        "Unable to run design audit");
  }

  /**
   * Deletes the stored AI design audit report for the specified project.
   *
   * <p>Delegates to {@code delete} targeting {@code /api/projects/{id}/ai/design-audit}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deleteDesignAudit(String token, UUID projectId) {
    delete(token, projectId, AUDIT_PATH, "Unable to clear design audit");
  }

  /**
   * Loads the saved AI material substitution recommendations for a shed project if available.
   *
   * <p>Delegates to {@code getOptional} targeting {@code /api/projects/{id}/ai/substitutions}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link MaterialSubstitutionReportDto}, or empty if none
   *     is stored
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public Optional<MaterialSubstitutionReportDto> getMaterialSubstitutions(
      String token, UUID projectId) {
    return getOptional(
        token,
        projectId,
        SUBSTITUTIONS_PATH,
        MaterialSubstitutionReportDto.class,
        "Unable to load material substitutions");
  }

  /**
   * Generates AI material substitution recommendations tailored to the supplied criteria.
   *
   * <p>Delegates to {@code postBody} targeting {@code /api/projects/{id}/ai/substitutions}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request substitution preferences and constraints
   * @return generated {@link MaterialSubstitutionReportDto}
   * @throws RemoteServiceException if generation fails or the planner service is unreachable
   */
  public MaterialSubstitutionReportDto runMaterialSubstitutions(
      String token, UUID projectId, MaterialSubstitutionRequest request) {
    return postBody(
        token,
        projectId,
        SUBSTITUTIONS_PATH,
        request,
        MaterialSubstitutionReportDto.class,
        "Unable to generate material substitutions");
  }

  /**
   * Deletes the stored AI material substitution report for the specified project.
   *
   * <p>Delegates to {@code delete} targeting {@code /api/projects/{id}/ai/substitutions}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deleteMaterialSubstitutions(String token, UUID projectId) {
    delete(token, projectId, SUBSTITUTIONS_PATH, "Unable to clear material substitutions");
  }

  /**
   * Loads the saved AI weekend build schedule for a shed project if available.
   *
   * <p>Delegates to {@code getOptional} targeting {@code /api/projects/{id}/ai/schedule}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link WeekendScheduleReportDto}, or empty if none is
   *     saved
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public Optional<WeekendScheduleReportDto> getWeekendSchedule(String token, UUID projectId) {
    return getOptional(
        token,
        projectId,
        SCHEDULE_PATH,
        WeekendScheduleReportDto.class,
        "Unable to load weekend build schedule");
  }

  /**
   * Generates an AI weekend-by-weekend build schedule for the specified project.
   *
   * <p>Delegates to {@code postBody} targeting {@code /api/projects/{id}/ai/schedule}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request scheduling constraints such as crew size or hours available
   * @return generated {@link WeekendScheduleReportDto}
   * @throws RemoteServiceException if schedule generation fails or the planner service is
   *     unreachable
   */
  public WeekendScheduleReportDto generateWeekendSchedule(
      String token, UUID projectId, WeekendScheduleRequest request) {
    return postBody(
        token,
        projectId,
        SCHEDULE_PATH,
        request,
        WeekendScheduleReportDto.class,
        "Unable to generate weekend build schedule");
  }

  /**
   * Deletes the stored AI weekend build schedule for the specified project.
   *
   * <p>Delegates to {@code delete} targeting {@code /api/projects/{id}/ai/schedule}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deleteWeekendSchedule(String token, UUID projectId) {
    delete(token, projectId, SCHEDULE_PATH, "Unable to clear weekend build schedule");
  }

  /**
   * Loads the saved AI planning permission explainer report for a shed project if available.
   *
   * <p>Delegates to {@code getOptional} targeting {@code /api/projects/{id}/ai/planning-explainer}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link PlanningExplainerReportDto}, or empty if none is
   *     stored
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public Optional<PlanningExplainerReportDto> getPlanningExplainer(String token, UUID projectId) {
    return getOptional(
        token,
        projectId,
        EXPLAINER_PATH,
        PlanningExplainerReportDto.class,
        "Unable to load planning explainer");
  }

  /**
   * Generates an AI planning permission explainer tailored to the project and location details.
   *
   * <p>Delegates to {@code postBody} targeting {@code /api/projects/{id}/ai/planning-explainer}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request planning context parameters
   * @return generated {@link PlanningExplainerReportDto}
   * @throws RemoteServiceException if explainer generation fails or the planner service is
   *     unreachable
   */
  public PlanningExplainerReportDto generatePlanningExplainer(
      String token, UUID projectId, PlanningExplainerRequest request) {
    return postBody(
        token,
        projectId,
        EXPLAINER_PATH,
        request,
        PlanningExplainerReportDto.class,
        "Unable to generate planning explainer");
  }

  /**
   * Deletes the stored AI planning permission explainer for the specified project.
   *
   * <p>Delegates to {@code delete} targeting {@code /api/projects/{id}/ai/planning-explainer}.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deletePlanningExplainer(String token, UUID projectId) {
    delete(token, projectId, EXPLAINER_PATH, "Unable to clear planning explainer");
  }

  /**
   * Executes an authenticated {@code GET} request for an optional AI report resource.
   *
   * <p>Returns {@link Optional#empty()} when the server responds with HTTP 204 No Content or a
   * {@code null} body, and otherwise wraps the deserialized {@code type} instance. Maps HTTP
   * response errors using {@code extractErrorMessage} and transport failures to HTTP 503.
   *
   * @param <T> expected report DTO type
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project substituted into {@code path}
   * @param path URI template containing {@code {id}}
   * @param type target class to deserialize from the response body
   * @param errorFallback fallback message if the error response body contains no message
   * @return {@link Optional} containing the report, or empty when none exists
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  private <T> Optional<T> getOptional(
      String token, UUID projectId, String path, Class<T> type, String errorFallback) {
    try {
      ResponseEntity<T> response =
          plannerRestClient
              .get()
              .uri(path, projectId)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .toEntity(type);
      if (response.getStatusCode().isSameCodeAs(HttpStatus.NO_CONTENT)
          || response.getBody() == null) {
        return Optional.empty();
      }
      return Optional.of(response.getBody());
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, errorFallback), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Executes an authenticated {@code POST} request without a request body.
   *
   * <p>Sends a {@code POST} to {@code path} with {@code projectId} bound to {@code {id}} and
   * deserializes the response as {@code type}. Maps HTTP error responses using {@code
   * extractErrorMessage} and transport failures to HTTP 503.
   *
   * @param <T> expected response DTO type
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project substituted into {@code path}
   * @param path URI template containing {@code {id}}
   * @param type target class to deserialize from the response body
   * @param errorFallback fallback message if the error response body contains no message
   * @return deserialized response DTO
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  private <T> T postEmpty(
      String token, UUID projectId, String path, Class<T> type, String errorFallback) {
    try {
      return plannerRestClient
          .post()
          .uri(path, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .body(type);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, errorFallback), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Executes an authenticated JSON {@code POST} request with a payload body.
   *
   * <p>Sends {@code payload} as {@code application/json} to {@code path} with {@code projectId}
   * bound to {@code {id}} and deserializes the response as {@code type}. Maps HTTP error responses
   * using {@code extractErrorMessage} and transport failures to HTTP 503.
   *
   * @param <T> expected response DTO type
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project substituted into {@code path}
   * @param path URI template containing {@code {id}}
   * @param payload request body object to serialize as JSON
   * @param type target class to deserialize from the response body
   * @param errorFallback fallback message if the error response body contains no message
   * @return deserialized response DTO
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  private <T> T postBody(
      String token,
      UUID projectId,
      String path,
      Object payload,
      Class<T> type,
      String errorFallback) {
    try {
      return plannerRestClient
          .post()
          .uri(path, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(payload)
          .retrieve()
          .body(type);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, errorFallback), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Executes an authenticated {@code DELETE} request for a project AI advisor resource.
   *
   * <p>Targets {@code path} with {@code projectId} bound to {@code {id}} and expects a bodiless
   * response. Maps HTTP error responses using {@code extractErrorMessage} and transport failures to
   * HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project substituted into {@code path}
   * @param path URI template containing {@code {id}}
   * @param errorFallback fallback message if the error response body contains no message
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  private void delete(String token, UUID projectId, String path, String errorFallback) {
    try {
      plannerRestClient
          .delete()
          .uri(path, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, errorFallback), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Extracts a server-supplied error message from an HTTP response exception.
   *
   * <p>Reads the response body and, when non-blank, parses it with Jackson {@code objectMapper} to
   * obtain the {@code "message"} JSON field. Falls back to {@code fallback} if the body is blank,
   * fails to parse, or has a blank/absent {@code "message"} node.
   *
   * @param ex HTTP error response exception thrown by {@code RestClient}
   * @param fallback default error message used when no non-blank message can be extracted
   * @return extracted server message, or {@code fallback}
   */
  private String extractErrorMessage(RestClientResponseException ex, String fallback) {
    String body = ex.getResponseBodyAsString();
    if (body.isBlank()) {
      return fallback;
    }
    try {
      JsonNode node = objectMapper.readTree(body);
      String message = node.path("message").asText("");
      return message.isBlank() ? fallback : message;
    } catch (IOException parseEx) {
      return fallback;
    }
  }
}
