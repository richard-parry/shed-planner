package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectVisual;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectVisualRepository extends JpaRepository<ProjectVisual, UUID> {

  /**
   * Retrieves the persisted generated visual metadata for a specific project and owner.
   *
   * <p>Used to look up existing shed visual renders or prompts associated with a project while
   * enforcing owner isolation. Spring Data JPA derives a query filtering by {@code projectId} and
   * {@code ownerId}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @return an {@link Optional} containing the matching visual record, or empty if none exists
   */
  Optional<ProjectVisual> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
