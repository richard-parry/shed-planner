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

  @GetMapping("/suppliers")
  public ResponseEntity<List<SupplierDto>> listSuppliers() {
    return ResponseEntity.ok(catalogService.listSuppliers());
  }

  @PostMapping("/suppliers")
  public ResponseEntity<SupplierDto> createSupplier(
      @Valid @RequestBody SaveSupplierRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createSupplier(request));
  }

  @PutMapping("/suppliers/{id}")
  public ResponseEntity<SupplierDto> updateSupplier(
      @PathVariable UUID id, @Valid @RequestBody SaveSupplierRequest request) {
    return ResponseEntity.ok(catalogService.updateSupplier(id, request));
  }

  @DeleteMapping("/suppliers/{id}")
  public ResponseEntity<Void> deleteSupplier(@PathVariable UUID id) {
    catalogService.deleteSupplier(id);
    return ResponseEntity.noContent().build();
  }

  @GetMapping("/materials")
  public ResponseEntity<List<CatalogMaterialDto>> listMaterials() {
    return ResponseEntity.ok(catalogService.listMaterials());
  }

  @PostMapping("/materials")
  public ResponseEntity<CatalogMaterialDto> createMaterial(
      @Valid @RequestBody SaveCatalogMaterialRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createMaterial(request));
  }

  @PutMapping("/materials/{id}")
  public ResponseEntity<CatalogMaterialDto> updateMaterial(
      @PathVariable UUID id, @Valid @RequestBody SaveCatalogMaterialRequest request) {
    return ResponseEntity.ok(catalogService.updateMaterial(id, request));
  }

  @DeleteMapping("/materials/{id}")
  public ResponseEntity<Void> deleteMaterial(@PathVariable UUID id) {
    catalogService.deleteMaterial(id);
    return ResponseEntity.noContent().build();
  }
}
