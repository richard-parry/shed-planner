package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.SaveCatalogMaterialRequest;
import com.shedplanner.planner.dto.SaveSupplierRequest;
import com.shedplanner.planner.dto.SupplierDto;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.SupplierRepository;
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

  /**
   * Lists all catalog suppliers ordered alphabetically by name.
   *
   * <p>Used by admin catalog views and material editing forms. Queries {@code
   * supplierRepository.findAllByOrderByNameAsc()} in a read-only transaction and maps each entity
   * via {@link CatalogSupport#toSupplierDto(Supplier)}.
   *
   * @return list of {@link SupplierDto} records sorted ascending by supplier name
   */
  @Transactional(readOnly = true)
  public List<SupplierDto> listSuppliers() {
    return supplierRepository.findAllByOrderByNameAsc().stream()
        .map(CatalogSupport::toSupplierDto)
        .toList();
  }

  /**
   * Creates and persists a new catalog supplier.
   *
   * <p>Used by admin catalog management endpoints. Trims {@code request.name()}, verifies
   * uniqueness via {@code supplierRepository.existsByName}, normalizes the category and trims
   * optional fields via {@link CatalogSupport}, persists the new {@link Supplier}, and returns its
   * DTO representation.
   *
   * @param request the supplier creation payload containing name, category, website, and notes
   * @return the persisted {@link SupplierDto}
   * @throws CatalogConflictException if a supplier with the same trimmed name already exists
   */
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

  /**
   * Updates an existing catalog supplier identified by {@code id}.
   *
   * <p>Used by admin catalog management to modify supplier details. Loads the {@link Supplier} by
   * ID, checks for name collisions if the trimmed name changed, normalizes category and trims
   * optional fields via {@link CatalogSupport}, saves the entity, and returns the updated DTO.
   *
   * @param id the UUID of the supplier to update
   * @param request the updated supplier fields
   * @return the updated {@link SupplierDto}
   * @throws CatalogNotFoundException if no supplier exists with {@code id}
   * @throws CatalogConflictException if the new trimmed name already belongs to another supplier
   */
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

  /**
   * Deletes an unreferenced catalog supplier by ID.
   *
   * <p>Used by admin catalog management while protecting referential integrity. Fetches the {@link
   * Supplier} by {@code id}, verifies no {@link CatalogMaterial} references it via {@code
   * catalogMaterialRepository.existsBySupplierId(id)}, and deletes the supplier entity.
   *
   * @param id the UUID of the supplier to delete
   * @throws CatalogNotFoundException if no supplier exists with {@code id}
   * @throws CatalogConflictException if one or more catalog materials still reference the supplier
   */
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

  /**
   * Lists all catalog materials ordered alphabetically by display name.
   *
   * <p>Used by admin catalog views and cost-table displays. Queries {@code
   * catalogMaterialRepository.findAllByOrderByDisplayNameAsc()} in a read-only transaction and
   * converts each item using {@link CatalogSupport#toMaterialDto(CatalogMaterial)}.
   *
   * @return list of {@link CatalogMaterialDto} records sorted ascending by display name
   */
  @Transactional(readOnly = true)
  public List<CatalogMaterialDto> listMaterials() {
    return catalogMaterialRepository.findAllByOrderByDisplayNameAsc().stream()
        .map(CatalogSupport::toMaterialDto)
        .toList();
  }

  /**
   * Creates and persists a new catalog material linked to an existing supplier.
   *
   * <p>Used by admin catalog management endpoints. Trims {@code request.materialKey()}, enforces
   * uniqueness via {@code catalogMaterialRepository.existsByMaterialKey}, resolves the referenced
   * {@link Supplier} by {@code request.supplierId()}, normalizes the category and trims display
   * fields, saves the new {@link CatalogMaterial}, and returns its DTO.
   *
   * @param request the material creation payload including key, display name, category, unit, cost,
   *     and supplier ID
   * @return the persisted {@link CatalogMaterialDto}
   * @throws CatalogConflictException if a material with the same trimmed {@code materialKey}
   *     already exists
   * @throws CatalogNotFoundException if no supplier exists with {@code request.supplierId()}
   */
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

  /**
   * Updates an existing catalog material identified by {@code id}.
   *
   * <p>Used by admin catalog management to adjust pricing, units, categories, or suppliers. Loads
   * the {@link CatalogMaterial} by {@code id}, verifies {@code materialKey} uniqueness if changed,
   * resolves the target {@link Supplier} by {@code request.supplierId()}, updates and saves the
   * entity, and returns the resulting DTO.
   *
   * @param id the UUID of the catalog material to update
   * @param request the updated material attributes and supplier reference
   * @return the updated {@link CatalogMaterialDto}
   * @throws CatalogNotFoundException if the material {@code id} or target {@code
   *     request.supplierId()} does not exist
   * @throws CatalogConflictException if the updated {@code materialKey} conflicts with another
   *     material
   */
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

  /**
   * Deletes an existing catalog material by ID.
   *
   * <p>Used by admin catalog management endpoints. Looks up the {@link CatalogMaterial} by {@code
   * id} and removes it via {@code catalogMaterialRepository.delete}.
   *
   * @param id the UUID of the catalog material to delete
   * @throws CatalogNotFoundException if no material exists with {@code id}
   */
  @Transactional
  public void deleteMaterial(UUID id) {
    CatalogMaterial material =
        catalogMaterialRepository
            .findById(id)
            .orElseThrow(() -> new CatalogNotFoundException(MATERIAL_NOT_FOUND + id));
    catalogMaterialRepository.delete(material);
  }

  /**
   * Returns all persisted catalog materials indexed by their unique {@code materialKey}.
   *
   * <p>Used by planning services when resolving unit prices and suppliers across many BOM items.
   * Fetches all materials in a read-only transaction and collects them into a {@link Map} keyed by
   * {@code CatalogMaterial::getMaterialKey}.
   *
   * @return map of {@code materialKey} to {@link CatalogMaterial}
   */
  @Transactional(readOnly = true)
  public Map<String, CatalogMaterial> findAllMaterialsByKey() {
    return catalogMaterialRepository.findAll().stream()
        .collect(Collectors.toMap(CatalogMaterial::getMaterialKey, Function.identity()));
  }
}
