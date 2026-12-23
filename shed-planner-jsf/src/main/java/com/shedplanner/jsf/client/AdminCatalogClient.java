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

  private RemoteServiceException toRemoteException(
      RestClientResponseException ex, String fallbackMessage) {
    String message = extractErrorMessage(ex.getResponseBodyAsString(), fallbackMessage);
    return new RemoteServiceException(ex.getStatusCode().value(), message, ex);
  }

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
