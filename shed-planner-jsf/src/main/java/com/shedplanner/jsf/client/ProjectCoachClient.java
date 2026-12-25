package com.shedplanner.jsf.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.CoachQuestionRequest;
import com.shedplanner.jsf.dto.ProjectCoachConversationDto;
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

@Component
public class ProjectCoachClient {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final String SERVICE_UNAVAILABLE = "Planner service unavailable";
  private static final String COACH_PATH = "/api/projects/{id}/coach";

  private final RestClient plannerRestClient;
  private final ObjectMapper objectMapper;

  public ProjectCoachClient(
      @Qualifier("plannerRestClient") RestClient plannerRestClient, ObjectMapper objectMapper) {
    this.plannerRestClient = plannerRestClient;
    this.objectMapper = objectMapper;
  }

  public Optional<ProjectCoachConversationDto> getConversation(String token, UUID projectId) {
    try {
      ResponseEntity<ProjectCoachConversationDto> response =
          plannerRestClient
              .get()
              .uri(COACH_PATH, projectId)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .toEntity(ProjectCoachConversationDto.class);
      if (response.getStatusCode().isSameCodeAs(HttpStatus.NO_CONTENT)
          || response.getBody() == null) {
        return Optional.empty();
      }
      return Optional.of(response.getBody());
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to load build coach conversation"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public ProjectCoachConversationDto askQuestion(
      String token, UUID projectId, CoachQuestionRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(COACH_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectCoachConversationDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, "Unable to ask the build coach"), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public void clearConversation(String token, UUID projectId) {
    try {
      plannerRestClient
          .delete()
          .uri(COACH_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to clear build coach conversation"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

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
