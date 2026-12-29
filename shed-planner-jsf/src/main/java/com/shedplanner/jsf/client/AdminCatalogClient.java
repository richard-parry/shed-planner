package com.shedplanner.jsf.client;

import com.shedplanner.jsf.dto.CatalogMaterialDto;
import com.shedplanner.jsf.dto.SaveCatalogMaterialRequest;
import com.shedplanner.jsf.dto.SaveSupplierRequest;
import com.shedplanner.jsf.dto.SupplierDto;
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
public class AdminCatalogClient {

  private static final String BEARER_PREFIX = "Bearer ";
  private static final String SERVICE_UNAVAILABLE = "Planner service unavailable";
  private static final String SUPPLIERS_PATH = "/api/admin/suppliers";
  private static final String SUPPLIER_BY_ID_PATH = "/api/admin/suppliers/{id}";
  private static final String MATERIALS_PATH = "/api/admin/materials";
  private static final String MATERIAL_BY_ID_PATH = "/api/admin/materials/{id}";

  private static final ParameterizedTypeReference<List<SupplierDto>> SUPPLIER_LIST_TYPE =
      new ParameterizedTypeReference<>() {};
  private static final ParameterizedTypeReference<List<CatalogMaterialDto>> MATERIAL_LIST_TYPE =
      new ParameterizedTypeReference<>() {};

  private final RestClient plannerRestClient;

  public AdminCatalogClient(@Qualifier("plannerRestClient") RestClient plannerRestClient) {
    this.plannerRestClient = plannerRestClient;
  }

  /**
   * Lists all catalog suppliers configured in the planner service for admin management.
   *
   * <p>Sends an authenticated {@code GET} request to {@code /api/admin/suppliers} with a bearer
   * token and returns an immutable copy of the response list, or an empty list if the response body
   * is {@code null}. HTTP error responses are converted via {@code toRemoteException} and transport
   * failures are mapped to HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @return immutable list of {@link SupplierDto} entries, or an empty list when none are returned
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public List<SupplierDto> listSuppliers(String token) {
    try {
      List<SupplierDto> suppliers =
          plannerRestClient
              .get()
              .uri(SUPPLIERS_PATH)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .body(SUPPLIER_LIST_TYPE);
      return suppliers == null ? List.of() : List.copyOf(suppliers);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to load suppliers");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Creates a new catalog supplier in the planner service.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/admin/suppliers} with the
   * supplied payload and deserializes the persisted {@link SupplierDto}. HTTP error responses are
   * translated via {@code toRemoteException}, and transport errors yield HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param request supplier creation payload
   * @return newly created {@link SupplierDto} returned by the planner service
   * @throws RemoteServiceException if the planner service rejects the request or is unreachable
   */
  public SupplierDto createSupplier(String token, SaveSupplierRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(SUPPLIERS_PATH)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(SupplierDto.class);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to create supplier");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Updates an existing catalog supplier identified by {@code id}.
   *
   * <p>Sends an authenticated JSON {@code PUT} request to {@code /api/admin/suppliers/{id}} with
   * the updated fields and returns the saved {@link SupplierDto}. HTTP error responses are
   * translated via {@code toRemoteException}, and transport errors yield HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param id unique identifier of the supplier to update
   * @param request updated supplier details
   * @return updated {@link SupplierDto} returned by the planner service
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public SupplierDto updateSupplier(String token, UUID id, SaveSupplierRequest request) {
    try {
      return plannerRestClient
          .put()
          .uri(SUPPLIER_BY_ID_PATH, id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(SupplierDto.class);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to update supplier");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Deletes an existing catalog supplier identified by {@code id}.
   *
   * <p>Sends an authenticated {@code DELETE} request to {@code /api/admin/suppliers/{id}} and
   * expects a bodiless success response. HTTP error responses are translated via {@code
   * toRemoteException}, and transport failures throw HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param id unique identifier of the supplier to delete
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deleteSupplier(String token, UUID id) {
    try {
      plannerRestClient
          .delete()
          .uri(SUPPLIER_BY_ID_PATH, id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to delete supplier");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Lists all catalog materials configured in the planner service for admin management.
   *
   * <p>Sends an authenticated {@code GET} request to {@code /api/admin/materials} and returns an
   * immutable copy of the deserialized list, or an empty list if the response body is {@code null}.
   * HTTP error responses are converted via {@code toRemoteException}, and transport failures yield
   * HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @return immutable list of {@link CatalogMaterialDto} records, or an empty list when none exist
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public List<CatalogMaterialDto> listMaterials(String token) {
    try {
      List<CatalogMaterialDto> materials =
          plannerRestClient
              .get()
              .uri(MATERIALS_PATH)
              .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
              .retrieve()
              .body(MATERIAL_LIST_TYPE);
      return materials == null ? List.of() : List.copyOf(materials);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to load catalog materials");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Creates a new catalog material in the planner service.
   *
   * <p>Sends an authenticated JSON {@code POST} request to {@code /api/admin/materials} with the
   * material specification and returns the persisted {@link CatalogMaterialDto}. HTTP errors are
   * mapped via {@code toRemoteException}, and transport failures produce HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param request material creation payload
   * @return newly created {@link CatalogMaterialDto} returned by the planner service
   * @throws RemoteServiceException if the planner service rejects the request or is unreachable
   */
  public CatalogMaterialDto createMaterial(String token, SaveCatalogMaterialRequest request) {
    try {
      return plannerRestClient
          .post()
          .uri(MATERIALS_PATH)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(CatalogMaterialDto.class);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to create material");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Updates an existing catalog material identified by {@code id}.
   *
   * <p>Sends an authenticated JSON {@code PUT} request to {@code /api/admin/materials/{id}} with
   * the updated material attributes and returns the saved {@link CatalogMaterialDto}. HTTP errors
   * are mapped via {@code toRemoteException}, and transport failures produce HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param id unique identifier of the material to update
   * @param request updated material payload
   * @return updated {@link CatalogMaterialDto} returned by the planner service
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public CatalogMaterialDto updateMaterial(
      String token, UUID id, SaveCatalogMaterialRequest request) {
    try {
      return plannerRestClient
          .put()
          .uri(MATERIAL_BY_ID_PATH, id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .contentType(MediaType.APPLICATION_JSON)
          .body(request)
          .retrieve()
          .body(CatalogMaterialDto.class);
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to update material");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Deletes a catalog material identified by {@code id}.
   *
   * <p>Sends an authenticated {@code DELETE} request to {@code /api/admin/materials/{id}} and
   * expects a bodiless response. HTTP error responses are translated via {@code toRemoteException},
   * and transport errors map to HTTP 503.
   *
   * @param token JWT bearer token used to authorize the admin request
   * @param id unique identifier of the material to delete
   * @throws RemoteServiceException if the planner service returns an error status or is unreachable
   */
  public void deleteMaterial(String token, UUID id) {
    try {
      plannerRestClient
          .delete()
          .uri(MATERIAL_BY_ID_PATH, id)
          .header(HttpHeaders.AUTHORIZATION, BEARER_PREFIX + token)
          .retrieve()
          .toBodilessEntity();
    } catch (RestClientResponseException ex) {
      throw toRemoteException(ex, "Unable to delete material");
    } catch (RestClientException ex) {
      throw new RemoteServiceException(503, SERVICE_UNAVAILABLE, ex);
    }
  }

  /**
   * Converts an HTTP error response from {@code RestClient} into a {@link RemoteServiceException}.
   *
   * <p>Extracts a human-readable error message from the response body via {@code
   * extractErrorMessage} (falling back to {@code fallbackMessage} when missing) and preserves the
   * original HTTP status code and cause.
   *
   * @param ex HTTP response exception thrown by {@code RestClient}
   * @param fallbackMessage default message used when the response body contains no message field
   * @return {@link RemoteServiceException} carrying the remote status code, message, and cause
   */
  private RemoteServiceException toRemoteException(
      RestClientResponseException ex, String fallbackMessage) {
    String message = extractErrorMessage(ex.getResponseBodyAsString(), fallbackMessage);
    return new RemoteServiceException(ex.getStatusCode().value(), message, ex);
  }

  /**
   * Extracts the JSON {@code "message"} string value from an error response body.
   *
   * <p>Returns {@code fallbackMessage} if {@code body} is blank, if the {@code "message":"..."}
   * marker is absent, or if no closing quote follows the value start. Otherwise returns the
   * substring between the opening and closing quotes without full JSON parsing.
   *
   * @param body raw HTTP error response body string
   * @param fallbackMessage message to return when extraction fails
   * @return extracted message text, or {@code fallbackMessage} if unavailable
   */
  private String extractErrorMessage(String body, String fallbackMessage) {
    if (body.isBlank()) {
      return fallbackMessage;
    }
    String marker = "\"message\":\"";
    int start = body.indexOf(marker);
    if (start < 0) {
      return fallbackMessage;
    }
    int valueStart = start + marker.length();
    int end = body.indexOf('"', valueStart);
    return end > valueStart ? body.substring(valueStart, end) : fallbackMessage;
  }
}
