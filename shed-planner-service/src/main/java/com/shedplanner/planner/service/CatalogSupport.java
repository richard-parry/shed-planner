package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.dto.CatalogMaterialDto;
import com.shedplanner.planner.dto.SupplierDto;
import java.util.Locale;
import java.util.Set;

/** Shared normalization and DTO mapping helpers for {@link CatalogService}. */
final class CatalogSupport {

  private static final Set<String> VALID_CATEGORIES =
      Set.of(CatalogService.CATEGORY_BUILDING_MATERIAL, CatalogService.CATEGORY_CONSUMABLE);

  private CatalogSupport() {}

  /**
   * Normalizes and validates a catalog item category string.
   *
   * <p>Used when creating or updating suppliers and materials so stored categories remain uniform.
   * Trims {@code category}, uppercases it using {@link Locale#ROOT}, and verifies membership in
   * {@link #VALID_CATEGORIES}.
   *
   * @param category the raw category string (expected {@code BUILDING_MATERIAL} or {@code
   *     CONSUMABLE})
   * @return the trimmed uppercase category string
   * @throws IllegalArgumentException if {@code category} is not {@code BUILDING_MATERIAL} or {@code
   *     CONSUMABLE}
   */
  static String normalizeCategory(String category) {
    String normalized = category.trim().toUpperCase(Locale.ROOT);
    if (!VALID_CATEGORIES.contains(normalized)) {
      throw new IllegalArgumentException(
          "Unsupported category '" + category + "'. Expected BUILDING_MATERIAL or CONSUMABLE.");
    }
    return normalized;
  }

  /**
   * Trims a nullable string and converts {@code null} to an empty string.
   *
   * <p>Used for optional supplier fields such as website and notes before persistence. Returns
   * {@code ""} when {@code value} is {@code null}, otherwise returns {@code value.trim()}.
   *
   * @param value the nullable input string
   * @return the trimmed string, or {@code ""} if {@code value} is {@code null}
   */
  static String trimToEmpty(String value) {
    return value == null ? "" : value.trim();
  }

  /**
   * Maps a {@link Supplier} domain entity to its {@link SupplierDto} API representation.
   *
   * <p>Used by {@link CatalogService} read and write operations to decouple persistence entities
   * from response DTOs. Copies ID, name, category, website, and notes fields directly.
   *
   * @param supplier the persisted supplier entity to convert
   * @return the corresponding {@link SupplierDto}
   */
  static SupplierDto toSupplierDto(Supplier supplier) {
    return new SupplierDto(
        supplier.getId(),
        supplier.getName(),
        supplier.getCategory(),
        supplier.getWebsite(),
        supplier.getNotes());
  }

  /**
   * Maps a {@link CatalogMaterial} entity and its owning {@link Supplier} to a {@link
   * CatalogMaterialDto}.
   *
   * <p>Used by {@link CatalogService} read and write operations to expose material attributes
   * alongside denormalized supplier ID and name. Reads {@code material.getSupplier()} and copies
   * all material and supplier summary fields into the DTO.
   *
   * @param material the persisted catalog material entity with an initialized supplier reference
   * @return the corresponding {@link CatalogMaterialDto}
   */
  static CatalogMaterialDto toMaterialDto(CatalogMaterial material) {
    Supplier supplier = material.getSupplier();
    return new CatalogMaterialDto(
        material.getId(),
        material.getMaterialKey(),
        material.getDisplayName(),
        material.getCategory(),
        material.getUnit(),
        material.getUnitCost(),
        supplier.getId(),
        supplier.getName());
  }
}
