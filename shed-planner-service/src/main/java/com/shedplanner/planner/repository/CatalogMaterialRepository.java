package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.CatalogMaterial;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogMaterialRepository extends JpaRepository<CatalogMaterial, UUID> {

  /**
   * Retrieves all catalog materials sorted alphabetically by display name in ascending order.
   *
   * <p>Derived Spring Data JPA query that issues a {@code SELECT} ordered by {@code displayName
   * ASC} for catalog listing views and AI material substitution context.
   *
   * @return a {@code List} of all {@link CatalogMaterial} entities ordered by {@code displayName}
   *     ascending
   */
  List<CatalogMaterial> findAllByOrderByDisplayNameAsc();

  /**
   * Looks up a catalog material by its unique canonical material key.
   *
   * <p>Derived Spring Data JPA query filtering by exact equality on {@code materialKey}, returning
   * an {@link Optional} so callers can handle missing keys without exceptions.
   *
   * @param materialKey the unique material key identifying the catalog item
   * @return an {@link Optional} containing the matching {@link CatalogMaterial}, or empty if none
   *     exists
   */
  Optional<CatalogMaterial> findByMaterialKey(String materialKey);

  /**
   * Checks whether a catalog material exists with the given canonical material key.
   *
   * <p>Derived Spring Data JPA existence query on {@code materialKey}, typically used for
   * uniqueness validation before creating or importing catalog materials without loading the full
   * entity.
   *
   * @param materialKey the unique material key to check
   * @return {@code true} if a {@link CatalogMaterial} with {@code materialKey} exists; {@code
   *     false} otherwise
   */
  boolean existsByMaterialKey(String materialKey);

  /**
   * Checks whether any catalog material references the specified supplier ID.
   *
   * <p>Derived Spring Data JPA existence query filtering on {@code supplier.id}, used to guard
   * supplier deletion or deactivation against foreign-key references from catalog items.
   *
   * @param supplierId the unique identifier of the supplier
   * @return {@code true} if at least one {@link CatalogMaterial} is linked to {@code supplierId};
   *     {@code false} otherwise
   */
  boolean existsBySupplierId(UUID supplierId);
}
