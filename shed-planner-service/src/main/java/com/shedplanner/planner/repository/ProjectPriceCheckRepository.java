package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectPriceCheck;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectPriceCheckRepository extends JpaRepository<ProjectPriceCheck, UUID> {

  /**
   * Retrieves the persisted price-check result for a specific project and owner.
   *
   * <p>Used when fetching or refreshing cached material price-check data for a project under
   * owner-scoped access control. Spring Data JPA derives a query filtering by {@code projectId} and
   * {@code ownerId}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @return an {@link Optional} containing the matching price-check record, or empty if absent
   */
  Optional<ProjectPriceCheck> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
