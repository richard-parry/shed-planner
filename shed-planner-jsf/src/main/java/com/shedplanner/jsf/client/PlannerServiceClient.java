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
