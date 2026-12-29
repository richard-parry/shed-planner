package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectCoachSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectCoachSessionRepository extends JpaRepository<ProjectCoachSession, UUID> {

  /**
   * Retrieves the persisted AI coach session for a specific project and owner.
   *
   * <p>Used to load ongoing build-coach conversation history and session state while ensuring only
   * the project owner can access it. Spring Data JPA derives a query filtering by {@code projectId}
   * and {@code ownerId}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @return an {@link Optional} containing the matching coach session, or empty if none exists
   */
  Optional<ProjectCoachSession> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
