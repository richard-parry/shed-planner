package com.shedplanner.planner.controller;

import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.SaveCatalogMaterialRequest;
import com.shedplanner.planner.dto.SaveSupplierRequest;
import com.shedplanner.planner.dto.SupplierDto;
import com.shedplanner.planner.service.CatalogService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminCatalogController {

  private final CatalogService catalogService;

  /**
   * Returns all catalog suppliers for administrative management.
   *
   * <p>Delegates to {@code catalogService.listSuppliers()} and wraps the resulting list in an HTTP
   * 200 OK response.
   *
   * @return HTTP 200 response containing all suppliers
   */
  @GetMapping("/suppliers")
  public ResponseEntity<List<SupplierDto>> listSuppliers() {
    return ResponseEntity.ok(catalogService.listSuppliers());
  }

  /**
   * Creates a new catalog supplier from the validated request payload.
   *
   * <p>Delegates persistence to {@code catalogService.createSupplier(request)} and returns HTTP 201
   * Created with the created {@code SupplierDto} body.
   *
   * @param request validated supplier creation request payload
   * @return HTTP 201 response containing the newly created supplier
   */
  @PostMapping("/suppliers")
  public ResponseEntity<SupplierDto> createSupplier(
      @Valid @RequestBody SaveSupplierRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSupplier(request));
  }

  /**
   * Updates an existing catalog supplier identified by {@code id}.
   *
   * <p>Passes the path ID and validated request body to {@code catalogService.updateSupplier(id,
   * request)} and returns HTTP 200 OK with the updated DTO.
   *
   * @param id unique identifier of the supplier to update
   * @param request validated supplier update request payload
   * @return HTTP 200 response containing the updated supplier
   */
  @PutMapping("/suppliers/{id}")
  public ResponseEntity<SupplierDto> updateSupplier(
      @PathVariable UUID id, @Valid @RequestBody SaveSupplierRequest request) {
    return ResponseEntity.ok(catalogService.updateSupplier(id, request));
  }

  /**
   * Deletes an existing catalog supplier identified by {@code id}.
   *
   * <p>Invokes {@code catalogService.deleteSupplier(id)} and returns an empty HTTP 204 No Content
   * response.
   *
   * @param id unique identifier of the supplier to delete
   * @return empty HTTP 204 No Content response
   */
  @DeleteMapping("/suppliers/{id}")
  public ResponseEntity<Void> deleteSupplier(@PathVariable UUID id) {
    catalogService.deleteSupplier(id);
    return ResponseEntity.noContent().build();
  }

  /**
   * Returns all catalog materials for administrative management.
   *
   * <p>Delegates to {@code catalogService.listMaterials()} and wraps the resulting list in an HTTP
   * 200 OK response.
   *
   * @return HTTP 200 response containing all catalog materials
   */
  @GetMapping("/materials")
  public ResponseEntity<List<CatalogMaterialDto>> listMaterials() {
    return ResponseEntity.ok(catalogService.listMaterials());
  }

  /**
   * Creates a new catalog material from the validated request payload.
   *
   * <p>Delegates persistence to {@code catalogService.createMaterial(request)} and returns HTTP 201
   * Created with the created {@code CatalogMaterialDto} body.
   *
   * @param request validated material creation request payload
   * @return HTTP 201 response containing the newly created catalog material
   */
  @PostMapping("/materials")
  public ResponseEntity<CatalogMaterialDto> createMaterial(
      @Valid @RequestBody SaveCatalogMaterialRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createMaterial(request));
  }

  /**
   * Updates an existing catalog material identified by {@code id}.
   *
   * <p>Passes the path ID and validated request body to {@code catalogService.updateMaterial(id,
   * request)} and returns HTTP 200 OK with the updated DTO.
   *
   * @param id unique identifier of the catalog material to update
   * @param request validated material update request payload
   * @return HTTP 200 response containing the updated catalog material
   */
  @PutMapping("/materials/{id}")
  public ResponseEntity<CatalogMaterialDto> updateMaterial(
      @PathVariable UUID id, @Valid @RequestBody SaveCatalogMaterialRequest request) {
    return ResponseEntity.ok(catalogService.updateMaterial(id, request));
  }

  /**
   * Deletes an existing catalog material identified by {@code id}.
   *
   * <p>Invokes {@code catalogService.deleteMaterial(id)} and returns an empty HTTP 204 No Content
   * response.
   *
   * @param id unique identifier of the catalog material to delete
   * @return empty HTTP 204 No Content response
   */
  @DeleteMapping("/materials/{id}")
  public ResponseEntity<Void> deleteMaterial(@PathVariable UUID id) {
    catalogService.deleteMaterial(id);
    return ResponseEntity.noContent().build();
  }
}
