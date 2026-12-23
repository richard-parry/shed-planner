package com.shedplanner.service.service;

import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.Supplier;
import com.shedplanner.service.dto.CatalogMaterialDto;
import com.shedplanner.service.dto.SaveCatalogMaterialRequest;
import com.shedplanner.service.dto.SaveSupplierRequest;
import com.shedplanner.service.dto.SupplierDto;
import com.shedplanner.service.repository.CatalogMaterialRepository;
import com.shedplanner.service.repository.SupplierRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogService {

  public static final String CATEGORY_BUILDING_MATERIAL = "BUILDING_MATERIAL";
  public static final String CATEGORY_CONSUMABLE = "CONSUMABLE";

  private static final String SUPPLIER_NOT_FOUND = "Supplier not found: ";
  private static final String MATERIAL_NOT_FOUND = "Material not found: ";

  private final SupplierRepository supplierRepository;
  private final CatalogMaterialRepository catalogMaterialRepository;

  @Transactional(readOnly = true)
  public List<SupplierDto> listSuppliers() {
    return supplierRepository.findAllByOrderByNameAsc().stream()
        .map(CatalogSupport::toSupplierDto)
        .toList();
  }

  @Transactional
  public SupplierDto createSupplier(SaveSupplierRequest request) {
    String name = request.name().trim();
    if (supplierRepository.existsByName(name)) {
      throw new CatalogConflictException("Supplier already exists: " + name);
    }
    Supplier supplier =
        new Supplier(
            name,
            CatalogSupport.normalizeCategory(request.category()),
            CatalogSupport.trimToEmpty(request.website()),
            CatalogSupport.trimToEmpty(request.notes()));
    return CatalogSupport.toSupplierDto(supplierRepository.save(supplier));
  }

  @Transactional
  public SupplierDto updateSupplier(UUID id, SaveSupplierRequest request) {
    Supplier supplier =
        supplierRepository
            .findById(id)
            .orElseThrow(() -> new CatalogNotFoundException(SUPPLIER_NOT_FOUND + id));
    String name = request.name().trim();
    if (!supplier.getName().equals(name) && supplierRepository.existsByName(name)) {
      throw new CatalogConflictException("Supplier already exists: " + name);
    }
    supplier.setName(name);
    supplier.setCategory(CatalogSupport.normalizeCategory(request.category()));
    supplier.setWebsite(CatalogSupport.trimToEmpty(request.website()));
    supplier.setNotes(CatalogSupport.trimToEmpty(request.notes()));
    return CatalogSupport.toSupplierDto(supplierRepository.save(supplier));
  }

  @Transactional
  public void deleteSupplier(UUID id) {
    Supplier supplier =
        supplierRepository
            .findById(id)
            .orElseThrow(() -> new CatalogNotFoundException(SUPPLIER_NOT_FOUND + id));
    if (catalogMaterialRepository.existsBySupplierId(id)) {
      throw new CatalogConflictException(
          "Cannot delete supplier referenced by catalog materials: " + supplier.getName());
    }
    supplierRepository.delete(supplier);
  }

  @Transactional(readOnly = true)
  public List<CatalogMaterialDto> listMaterials() {
    return catalogMaterialRepository.findAllByOrderByDisplayNameAsc().stream()
        .map(CatalogSupport::toMaterialDto)
        .toList();
  }

  @Transactional
  public CatalogMaterialDto createMaterial(SaveCatalogMaterialRequest request) {
    String key = request.materialKey().trim();
    if (catalogMaterialRepository.existsByMaterialKey(key)) {
      throw new CatalogConflictException("Material key already exists: " + key);
    }
    Supplier supplier =
        supplierRepository
            .findById(request.supplierId())
            .orElseThrow(
                () -> new CatalogNotFoundException(SUPPLIER_NOT_FOUND + request.supplierId()));
    CatalogMaterial material =
        new CatalogMaterial(
            key,
            request.displayName().trim(),
            CatalogSupport.normalizeCategory(request.category()),
            request.unit().trim(),
            request.unitCost(),
            supplier);
    return CatalogSupport.toMaterialDto(catalogMaterialRepository.save(material));
  }

  @Transactional
  public CatalogMaterialDto updateMaterial(UUID id, SaveCatalogMaterialRequest request) {
    CatalogMaterial material =
        catalogMaterialRepository
            .findById(id)
            .orElseThrow(() -> new CatalogNotFoundException(MATERIAL_NOT_FOUND + id));
    String key = request.materialKey().trim();
    if (!material.getMaterialKey().equals(key)
        && catalogMaterialRepository.existsByMaterialKey(key)) {
      throw new CatalogConflictException("Material key already exists: " + key);
    }
    Supplier supplier =
        supplierRepository
            .findById(request.supplierId())
            .orElseThrow(
                () -> new CatalogNotFoundException(SUPPLIER_NOT_FOUND + request.supplierId()));
    material.setMaterialKey(key);
    material.setDisplayName(request.displayName().trim());
    material.setCategory(CatalogSupport.normalizeCategory(request.category()));
    material.setUnit(request.unit().trim());
    material.setUnitCost(request.unitCost());
    material.setSupplier(supplier);
    return CatalogSupport.toMaterialDto(catalogMaterialRepository.save(material));
  }

  @Transactional
  public void deleteMaterial(UUID id) {
    CatalogMaterial material =
        catalogMaterialRepository
            .findById(id)
            .orElseThrow(() -> new CatalogNotFoundException(MATERIAL_NOT_FOUND + id));
    catalogMaterialRepository.delete(material);
  }

  @Transactional(readOnly = true)
  public Map<String, CatalogMaterial> findAllMaterialsByKey() {
    return catalogMaterialRepository.findAll().stream()
        .collect(Collectors.toMap(CatalogMaterial::getMaterialKey, Function.identity()));
  }
}
