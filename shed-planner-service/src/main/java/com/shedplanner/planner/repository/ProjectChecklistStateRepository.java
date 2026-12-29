package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectChecklistState;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectChecklistStateRepository
    extends JpaRepository<ProjectChecklistState, UUID> {

  /**
   * Retrieves all persisted checklist state entries for a project owned by a given user.
   *
   * <p>Used to reconstruct a user's checklist completion progress when loading a project. Spring
   * Data JPA derives a query filtering {@code ProjectChecklistState} records by {@code projectId}
   * and {@code ownerId}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @return list of matching checklist state entries for the project and owner
   */
  List<ProjectChecklistState> findByProjectIdAndOwnerId(UUID projectId, String ownerId);

  /**
   * Retrieves a single checklist state entry by project, owner, and checklist item key.
   *
   * <p>Used before updating or toggling an individual checklist item so existing state can be
   * inspected or modified in an owner-scoped manner. Spring Data JPA derives a query filtering by
   * {@code projectId}, {@code ownerId}, and {@code itemKey}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @param itemKey unique key identifying the checklist item within the project
   * @return an {@link Optional} containing the matching checklist state entry, or empty if absent
   */
  Optional<ProjectChecklistState> findByProjectIdAndOwnerIdAndItemKey(
      UUID projectId, String ownerId, String itemKey);

  /**
   * Deletes a single checklist state entry matching the given project, owner, and item key.
   *
   * <p>Used to clear or reset an individual checklist item's saved state without removing other
   * items on the project. Spring Data JPA derives a delete query scoped by {@code projectId},
   * {@code ownerId}, and {@code itemKey}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @param itemKey unique key identifying the checklist item to delete
   */
  void deleteByProjectIdAndOwnerIdAndItemKey(UUID projectId, String ownerId, String itemKey);
}
