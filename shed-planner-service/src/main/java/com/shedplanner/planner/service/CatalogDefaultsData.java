package com.shedplanner.planner.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Immutable representation of {@code lookups/catalog-defaults.yml}. */
record CatalogDefaultsData(List<SeedSupplier> suppliers, List<SeedMaterial> materials) {

  CatalogDefaultsData {
    suppliers = suppliers == null ? List.of() : List.copyOf(suppliers);
    materials = materials == null ? List.of() : List.copyOf(materials);
  }

  SeedMaterial findMaterial(String materialKey) {
    return materialIndex().get(materialKey);
  }

  Map<String, SeedMaterial> materialIndex() {
    return materials.stream()
        .collect(
            Collectors.toUnmodifiableMap(
                SeedMaterial::materialKey, Function.identity(), (a, b) -> a));
  }

  record SeedSupplier(String name, String category, String website, String notes) {}

  record SeedMaterial(
      String materialKey,
      String displayName,
      String category,
      String unit,
      String unitCost,
      String supplierName) {}
}
