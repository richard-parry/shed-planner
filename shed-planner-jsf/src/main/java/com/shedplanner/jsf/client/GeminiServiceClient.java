package com.shedplanner.jsf.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.SaveGeminiKeyRequest;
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
public class GeminiServiceClient {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final String SERVICE_UNAVAILABLE = "Planner service unavailable";
  private static final String SETTINGS_PATH = "/api/gemini-settings";
  private static final String VISUAL_PATH = "/api/projects/{id}/visual";
  private static final String PRICE_CHECK_PATH = "/api/projects/{id}/price-check";

  private final RestClient plannerRestClient;
  private final ObjectMapper objectMapper;

  public GeminiServiceClient(
      @Qualifier("plannerRestClient") RestClient plannerRestClient, ObjectMapper objectMapper) {
    this.plannerRestClient = plannerRestClient;
    this.objectMapper = objectMapper;
  }

  public GeminiKeyStatusDto getKeyStatus(String token) {
    try {
      GeminiKeyStatusDto status =
          plannerRestClient
              .get()
              .uri(SETTINGS_PATH)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .body(GeminiKeyStatusDto.class);
      return status == null ? new GeminiKeyStatusDto(false, "", null, false, "") : status;
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to load Gemini API key status"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public GeminiKeyStatusDto saveApiKey(String token, String apiKey) {
    try {
      return plannerRestClient
          .put()
          .uri(SETTINGS_PATH)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(new SaveGeminiKeyRequest(apiKey))
          .retrieve()
          .body(GeminiKeyStatusDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, "Unable to save Gemini API key"), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public void deleteApiKey(String token) {
    try {
      plannerRestClient
          .delete()
          .uri(SETTINGS_PATH)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to remove Gemini API key"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public Optional<ProjectVisualDto> getProjectVisual(String token, UUID projectId) {
    try {
      ResponseEntity<ProjectVisualDto> response =
          plannerRestClient
              .get()
              .uri(VISUAL_PATH, projectId)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .toEntity(ProjectVisualDto.class);
      if (response.getStatusCode().isSameCodeAs(HttpStatus.NO_CONTENT)
          || response.getBody() == null) {
        return Optional.empty();
      }
      return Optional.of(response.getBody());
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(), extractErrorMessage(ex, "Unable to load concept visual"), ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public ProjectVisualDto generateProjectVisual(
      String token, UUID projectId, GenerateVisualRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(VISUAL_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectVisualDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to generate concept visual"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public void deleteProjectVisual(String token, UUID projectId) {
    try {
      plannerRestClient
          .delete()
          .uri(VISUAL_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to remove concept visual"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public Optional<ProjectPriceCheckDto> getProjectPriceCheck(String token, UUID projectId) {
    try {
      ResponseEntity<ProjectPriceCheckDto> response =
          plannerRestClient
              .get()
              .uri(PRICE_CHECK_PATH, projectId)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .toEntity(ProjectPriceCheckDto.class);
      if (response.getStatusCode().isSameCodeAs(HttpStatus.NO_CONTENT)
          || response.getBody() == null) {
        return Optional.empty();
      }
      return Optional.of(response.getBody());
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to load live material prices"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public ProjectPriceCheckDto runProjectPriceCheck(
      String token, UUID projectId, CheckPricesRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(PRICE_CHECK_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectPriceCheckDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to check live UK material prices"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  public void deleteProjectPriceCheck(String token, UUID projectId) {
    try {
      plannerRestClient
          .delete()
          .uri(PRICE_CHECK_PATH, projectId)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to clear live price check"),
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
