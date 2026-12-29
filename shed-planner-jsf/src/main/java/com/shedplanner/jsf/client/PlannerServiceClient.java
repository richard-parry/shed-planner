package com.shedplanner.jsf.client;

import com.shedplanner.jsf.dto.CreateProjectRequest;
import com.shedplanner.jsf.dto.DiyChecklistDto;
import com.shedplanner.jsf.dto.ProjectDetailDto;
import com.shedplanner.jsf.dto.ProjectPreviewDto;
import com.shedplanner.jsf.dto.ProjectPreviewRequest;
import com.shedplanner.jsf.dto.ProjectSummaryDto;
import com.shedplanner.jsf.dto.UpdateChecklistItemRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

@Component
public class PlannerServiceClient {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final String SERVICE_UNAVAILABLE = "Planner service unavailable";
  private static final ParameterizedTypeReference<List<ProjectSummaryDto>> PROJECT_LIST_TYPE =
      new ParameterizedTypeReference<>() {};

  private final RestClient plannerRestClient;

  public PlannerServiceClient(@Qualifier("plannerRestClient") RestClient plannerRestClient) {
    this.plannerRestClient = plannerRestClient;
  }

  /**
   * Lists summary information for all shed projects visible to the caller.
   *
   * <p>Builds a {@code GET} request to {@code /api/projects} and attaches an {@code Authorization}
   * bearer header only when {@code token} is non-null and non-blank. Returns an immutable copy of
   * the project list, or an empty list if the body is {@code null}. HTTP error responses preserve
   * their status code; transport errors map to HTTP 503.
   *
   * @param token optional JWT bearer token; omitted if {@code null} or blank
   * @return immutable list of {@link ProjectSummaryDto} items, or an empty list when none are
   *     returned
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public List<ProjectSummaryDto> listProjects(String token) {
    try {
      RestClient.RequestHeadersSpec<?> spec = plannerRestClient.get().uri("/api/projects");
      if (token != null && !token.isBlank()) {
        spec = spec.header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token);
      }
      List<ProjectSummaryDto> projects = spec.retrieve().body(PROJECT_LIST_TYPE);
      return projects == null ? List.of() : List.copyOf(projects);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(ex.getStatusCode().value(), "Unable to load projects", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Computes a non-persisted shed project calculation preview from draft specifications.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/projects/preview} and
   * deserializes the calculated {@link ProjectPreviewDto}. Maps HTTP response errors to a {@link
   * RemoteServiceException} with the remote status code and transport failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param request project dimensions, roof, cladding, and foundation specification to preview
   * @return calculated {@link ProjectPreviewDto} without persisting a project
   * @throws RemoteServiceException if preview generation fails or the planner service is
   *     unreachable
   */
  public ProjectPreviewDto previewProject(String token, ProjectPreviewRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri("/api/projects/preview")
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectPreviewDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), "Unable to generate project preview", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Creates and persists a new shed project in the planner service.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/projects} with the project
   * definition and returns the full {@link ProjectDetailDto}. Maps HTTP response errors to a {@link
   * RemoteServiceException} retaining the remote status code and transport failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param request project creation payload
   * @return newly created {@link ProjectDetailDto}
   * @throws RemoteServiceException if creation is rejected or the planner service is unreachable
   */
  public ProjectDetailDto createProject(String token, CreateProjectRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri("/api/projects")
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectDetailDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(ex.getStatusCode().value(), "Unable to create project", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Retrieves the complete details of an existing shed project by ID.
   *
   * <p>Issues an authenticated {@code GET} request to {@code /api/projects/{id}} and deserializes
   * the {@link ProjectDetailDto}. Maps HTTP response errors using the remote status code and
   * transport errors to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param id unique identifier of the project to fetch
   * @return full {@link ProjectDetailDto} for the requested project
   * @throws RemoteServiceException if the project cannot be loaded or the planner service is
   *     unreachable
   */
  public ProjectDetailDto getProject(String token, UUID id) {
    try {
      return plannerRestClient
          .get()
          .uri("/api/projects/{id}", id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .body(ProjectDetailDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(ex.getStatusCode().value(), "Unable to load project", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Updates an existing shed project's specifications and recalculates its plan.
   *
   * <p>Sends an authenticated JSON {@code PUT} request to {@code /api/projects/{id}} and returns
   * the updated {@link ProjectDetailDto}. Maps HTTP response errors using the remote status code
   * and transport failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param id unique identifier of the project to update
   * @param request updated project specification payload
   * @return updated {@link ProjectDetailDto} returned by the planner service
   * @throws RemoteServiceException if the update fails or the planner service is unreachable
   */
  public ProjectDetailDto updateProject(String token, UUID id, CreateProjectRequest request) {
    try {
      return plannerRestClient
          .put()
          .uri("/api/projects/{id}", id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectDetailDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(ex.getStatusCode().value(), "Unable to update project", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Updates the completion state of a single DIY build checklist item on a project.
   *
   * <p>Sends an authenticated JSON {@code PUT} request to {@code /api/projects/{id}/checklist} and
   * returns the refreshed {@link DiyChecklistDto}. Maps HTTP response errors using the remote
   * status code and transport failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param id unique identifier of the owning project
   * @param request checklist item identifier and new state
   * @return updated {@link DiyChecklistDto} for the project
   * @throws RemoteServiceException if the checklist update fails or the planner service is
   *     unreachable
   */
  public DiyChecklistDto updateChecklistItem(
      String token, UUID id, UpdateChecklistItemRequest request) {
    try {
      return plannerRestClient
          .put()
          .uri("/api/projects/{id}/checklist", id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(DiyChecklistDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), "Unable to update checklist item", ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }
}
