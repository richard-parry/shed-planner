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

  /**
   * Loads the existing build coach conversation for a shed project if one has started.
   *
   * <p>Issues an authenticated {@code GET} request to {@code /api/projects/{id}/coach}. Returns
   * {@link Optional#empty()} if the server returns HTTP 204 No Content or a {@code null} body. Maps
   * HTTP error responses via {@code extractErrorMessage} and transport errors to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link ProjectCoachConversationDto}, or empty if no
   *     conversation exists
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Submits a question to the project's AI build coach and returns the updated conversation.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/projects/{id}/coach}
   * containing the user's question and returns the updated {@link ProjectCoachConversationDto}
   * including the new turn. Maps HTTP error responses via {@code extractErrorMessage} and transport
   * failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request question payload sent to the build coach
   * @return updated {@link ProjectCoachConversationDto} containing the conversation history
   * @throws RemoteServiceException if the coach request fails or the planner service is unreachable
   */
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

  /**
   * Clears the build coach conversation history for the specified project.
   *
   * <p>Issues an authenticated {@code DELETE} request to {@code /api/projects/{id}/coach} expecting
   * a bodiless response. Translates HTTP error responses via {@code extractErrorMessage} and
   * transport errors to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Parses a user-facing error message from a {@link RestClientResponseException} response body.
   *
   * <p>Reads the response body string and, if non-blank, parses it via Jackson {@code objectMapper}
   * to extract the {@code "message"} field. Returns {@code fallback} when the body is blank,
   * unparseable, or lacks a non-blank {@code "message"} property.
   *
   * @param ex HTTP error response exception thrown by {@code RestClient}
   * @param fallback default message returned when extraction fails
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
