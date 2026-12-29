package com.shedplanner.planner.service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Immutable representation of {@code lookups/catalog-defaults.yml}. */
record CatalogDefaultsData(List<SeedSupplier> suppliers, List<SeedMaterial> materials) {

  /**
   * Defensively copies the parsed supplier and material seed lists.
   *
   * <p>Replaces {@code null} lists with {@link List#of()} and wraps non-null lists with {@link
   * List#copyOf} so the lookup snapshot cannot be mutated after loading.
   */
  CatalogDefaultsData {
    suppliers = suppliers == null ? List.of() : List.copyOf(suppliers);
    materials = materials == null ? List.of() : List.copyOf(materials);
  }

  /**
   * Looks up a default seed material by its unique material key.
   *
   * <p>Used by fallback pricing/material resolution when a key is missing from the database
   * catalog. Indexes {@link #materials()} via {@link #materialIndex()} and retrieves the entry
   * matching {@code materialKey}.
   *
   * @param materialKey the unique material key (for example, {@code "osb3_18mm"})
   * @return the matching {@link SeedMaterial}, or {@code null} if not defined in defaults
   */
  SeedMaterial findMaterial(String materialKey) {
    return materialIndex().get(materialKey);
  }

  /**
   * Builds an unmodifiable lookup map of all seed materials keyed by {@code materialKey}.
   *
   * <p>Used by {@link #findMaterial(String)} and catalog callers needing key-based access to
   * default materials. Streams {@link #materials()} into an unmodifiable map, keeping the first
   * entry if duplicate keys ever appear.
   *
   * @return an unmodifiable map from {@code materialKey} to {@link SeedMaterial}
   */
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
