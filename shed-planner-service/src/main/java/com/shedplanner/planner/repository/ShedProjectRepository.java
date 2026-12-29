package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ShedProject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShedProjectRepository extends JpaRepository<ShedProject, UUID> {

  /**
   * Lists all shed projects belonging to a given owner ordered newest first.
   *
   * <p>Used to populate a user's project list in reverse chronological order. Spring Data JPA
   * derives a query filtering by {@code ownerId} and sorting by {@code createdAt} descending.
   *
   * @param ownerId identifier of the project owner
   * @return list of the owner's shed projects ordered by creation timestamp descending
   */
  List<ShedProject> findByOwnerIdOrderByCreatedAtDesc(String ownerId);

  /**
   * Retrieves a single shed project by its identifier and owner identifier.
   *
   * <p>Used for owner-verified project lookup on read, update, and delete operations so users
   * cannot access projects they do not own. Spring Data JPA derives a query matching both {@code
   * id} and {@code ownerId}.
   *
   * @param id unique identifier of the shed project
   * @param ownerId identifier of the expected project owner
   * @return an {@link Optional} containing the matching project, or empty if not found or unowned
   */
  Optional<ShedProject> findByIdAndOwnerId(UUID id, String ownerId);
}
