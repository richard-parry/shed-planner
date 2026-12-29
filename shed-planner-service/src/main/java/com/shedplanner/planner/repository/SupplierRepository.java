package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.Supplier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

  /**
   * Retrieves all configured suppliers sorted alphabetically by name in ascending order.
   *
   * <p>Used when presenting supplier listings or lookup choices in a deterministic order. Spring
   * Data JPA derives a query selecting all {@code Supplier} entities ordered by {@code name}
   * ascending.
   *
   * @return list of all suppliers sorted by name ascending
   */
  List<Supplier> findAllByOrderByNameAsc();

  /**
   * Checks whether a supplier with the given exact name already exists.
   *
   * <p>Used during seeding or validation to avoid creating duplicate supplier records. Spring Data
   * JPA derives an existence check filtered by {@code name}.
   *
   * @param name supplier name to check
   * @return {@code true} if a supplier with that name exists, {@code false} otherwise
   */
  boolean existsByName(String name);

  /**
   * Retrieves a supplier by its exact name.
   *
   * <p>Used to resolve a specific supplier entity when seeding or referencing suppliers by name.
   * Spring Data JPA derives a query filtered by {@code name}.
   *
   * @param name exact supplier name to search for
   * @return an {@link Optional} containing the matching supplier, or empty if none matches
   */
  Optional<Supplier> findByName(String name);
}
