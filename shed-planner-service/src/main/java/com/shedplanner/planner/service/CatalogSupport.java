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

  static String normalizeCategory(String category) {
    String normalized = category.trim().toUpperCase(Locale.ROOT);
    if (!VALID_CATEGORIES.contains(normalized)) {
      throw new IllegalArgumentException(
          "Unsupported category '" + category + "'. Expected BUILDING_MATERIAL or CONSUMABLE.");
    }
    return normalized;
  }

  static String trimToEmpty(String value) {
    return value == null ? "" : value.trim();
  }

  static SupplierDto toSupplierDto(Supplier supplier) {
    return new SupplierDto(
        supplier.getId(),
        supplier.getName(),
        supplier.getCategory(),
        supplier.getWebsite(),
        supplier.getNotes());
  }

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
