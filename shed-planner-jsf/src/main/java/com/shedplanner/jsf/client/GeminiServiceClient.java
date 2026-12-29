package com.shedplanner.jsf.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.shedplanner.jsf.dto.CheckPricesRequest;
import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import com.shedplanner.jsf.dto.GenerateVisualRequest;
import com.shedplanner.jsf.dto.GenerateVisualViewRequest;
import com.shedplanner.jsf.dto.ProjectPriceCheckDto;
import com.shedplanner.jsf.dto.ProjectVisualDto;
import com.shedplanner.jsf.dto.SaveGeminiKeyRequest;
import com.shedplanner.jsf.dto.UpdateAiProviderRequest;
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
  private static final String PROVIDER_PATH = "/api/gemini-settings/provider";
  private static final String VISUAL_PATH = "/api/projects/{id}/visual";
  private static final String VISUAL_VIEW_PATH = "/api/projects/{id}/visual/views/{viewKey}";
  private static final String PRICE_CHECK_PATH = "/api/projects/{id}/price-check";
  private static final GeminiKeyStatusDto EMPTY_STATUS =
      new GeminiKeyStatusDto(false, "", null, false, "", "", "AUTO");

  private final RestClient plannerRestClient;
  private final ObjectMapper objectMapper;

  public GeminiServiceClient(
      @Qualifier("plannerRestClient") RestClient plannerRestClient, ObjectMapper objectMapper) {
    this.plannerRestClient = plannerRestClient;
    this.objectMapper = objectMapper;
  }

  /**
   * Retrieves the current user's Gemini API key and AI provider configuration status.
   *
   * <p>Issues an authenticated {@code GET} request to {@code /api/gemini-settings}. Returns {@code
   * EMPTY_STATUS} if the service returns a {@code null} body; otherwise propagates remote errors
   * using {@code extractErrorMessage} or throws HTTP 503 on connectivity failure.
   *
   * @param token JWT bearer token for the authenticated user
   * @return {@link GeminiKeyStatusDto} describing saved key presence and provider preference
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public GeminiKeyStatusDto getKeyStatus(String token) {
    try {
      GeminiKeyStatusDto status =
          plannerRestClient
              .get()
              .uri(SETTINGS_PATH)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .body(GeminiKeyStatusDto.class);
      return status == null ? EMPTY_STATUS : status;
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to load Gemini API key status"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Saves or replaces the authenticated user's personal Gemini API key.
   *
   * <p>Sends a {@code PUT} request to {@code /api/gemini-settings} carrying a {@link
   * SaveGeminiKeyRequest} JSON body and returns the updated {@link GeminiKeyStatusDto}. HTTP errors
   * extract the server message via {@code extractErrorMessage}; transport failures throw HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param apiKey Gemini API key string to store
   * @return updated {@link GeminiKeyStatusDto} after persisting the key
   * @throws RemoteServiceException if validation fails, the request is rejected, or the service is
   *     unreachable
   */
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

  /**
   * Updates the authenticated user's preferred AI provider setting.
   *
   * <p>Sends a {@code PUT} request to {@code /api/gemini-settings/provider} with an {@link
   * UpdateAiProviderRequest} JSON body and returns the refreshed {@link GeminiKeyStatusDto}. HTTP
   * errors extract the server message via {@code extractErrorMessage}, and transport errors throw
   * HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param preference provider preference identifier (for example {@code AUTO})
   * @return updated {@link GeminiKeyStatusDto} reflecting the new preference
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public GeminiKeyStatusDto updateProviderPreference(String token, String preference) {
    try {
      return plannerRestClient
          .put()
          .uri(PROVIDER_PATH)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(new UpdateAiProviderRequest(preference))
          .retrieve()
          .body(GeminiKeyStatusDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to update AI provider preference"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Removes the authenticated user's stored Gemini API key from the planner service.
   *
   * <p>Issues an authenticated {@code DELETE} request to {@code /api/gemini-settings} expecting a
   * bodiless response. Translates HTTP response errors via {@code extractErrorMessage} and
   * transport errors to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Fetches the saved concept visual for a shed project if one has been generated.
   *
   * <p>Sends an authenticated {@code GET} request to {@code /api/projects/{id}/visual}. Returns
   * {@link Optional#empty()} when the server responds with HTTP 204 No Content or a {@code null}
   * body; otherwise wraps the {@link ProjectVisualDto}. HTTP errors extract the message via {@code
   * extractErrorMessage} and transport failures throw HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link ProjectVisualDto}, or empty if none exists
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Generates and stores a new AI concept visual for the specified shed project.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/projects/{id}/visual} with
   * the visual generation parameters and returns the resulting {@link ProjectVisualDto}. HTTP error
   * responses use {@code extractErrorMessage}, and transport failures throw HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request visual generation options
   * @return generated {@link ProjectVisualDto} returned by the planner service
   * @throws RemoteServiceException if generation fails or the planner service is unreachable
   */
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

  /**
   * Generates and upserts a single AI concept visual view for the specified shed project.
   *
   * <p>Used when invoking LocalAI sequentially so each view is rendered in its own HTTP request
   * with a shared deterministic seed.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param viewKey canonical view key identifier
   * @param request per-view visual generation options including seed and reset flag
   * @return updated {@link ProjectVisualDto} returned by the planner service
   * @throws RemoteServiceException if generation fails or the planner service is unreachable
   */
  public ProjectVisualDto generateProjectVisualView(
      String token, UUID projectId, String viewKey, GenerateVisualViewRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(VISUAL_VIEW_PATH, projectId, viewKey)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(ProjectVisualDto.class);
    } catch (RestClientResponseException ex) {
      throw new RemoteServiceException(
          ex.getStatusCode().value(),
          extractErrorMessage(ex, "Unable to generate concept visual view"),
          ex);
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Deletes the stored AI concept visual for the specified project.
   *
   * <p>Issues an authenticated {@code DELETE} request to {@code /api/projects/{id}/visual} and
   * awaits a bodiless response. Maps HTTP errors via {@code extractErrorMessage} and transport
   * errors to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Fetches the cached live material price check for a shed project if present.
   *
   * <p>Sends an authenticated {@code GET} request to {@code /api/projects/{id}/price-check}.
   * Returns {@link Optional#empty()} when the response status is HTTP 204 No Content or the body is
   * {@code null}. Translates HTTP errors using {@code extractErrorMessage} and transport failures
   * to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @return {@link Optional} containing the {@link ProjectPriceCheckDto}, or empty if none is saved
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Executes a live UK material price check for the specified project.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/projects/{id}/price-check}
   * with the price check options and returns the resulting {@link ProjectPriceCheckDto}. HTTP error
   * responses use {@code extractErrorMessage}, and transport failures throw HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @param request price check parameters
   * @return {@link ProjectPriceCheckDto} containing live pricing results
   * @throws RemoteServiceException if the price check fails or the planner service is unreachable
   */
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

  /**
   * Clears any stored live material price check for the specified project.
   *
   * <p>Issues an authenticated {@code DELETE} request to {@code /api/projects/{id}/price-check}
   * expecting a bodiless response. Maps HTTP errors via {@code extractErrorMessage} and transport
   * failures to HTTP 503.
   *
   * @param token JWT bearer token for the authenticated user
   * @param projectId unique identifier of the target project
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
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

  /**
   * Parses a user-facing error message from a {@link RestClientResponseException} JSON body.
   *
   * <p>Reads the response body string and, if non-blank, parses it with Jackson {@code
   * objectMapper} to extract the {@code "message"} field. Returns {@code fallback} if the body is
   * blank, invalid JSON, or has a blank/missing {@code "message"} property.
   *
   * @param ex HTTP error response exception thrown by {@code RestClient}
   * @param fallback default message returned when no non-blank error message can be extracted
   * @return extracted server error message, or {@code fallback}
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
