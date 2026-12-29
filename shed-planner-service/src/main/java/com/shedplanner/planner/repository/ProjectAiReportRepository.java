package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectAiReport;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectAiReportRepository extends JpaRepository<ProjectAiReport, UUID> {

  /**
   * Retrieves a persisted AI report matching a specific project, owner, and report type.
   *
   * <p>Used when loading a cached or previously generated AI report (such as a checklist or
   * narrative) while enforcing owner-scoped access control. Spring Data JPA derives a query
   * filtering by {@code projectId}, {@code ownerId}, and {@code reportType}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @param reportType discriminator identifying the AI report category
   * @return an {@link Optional} containing the matching report, or empty if none exists
   */
  Optional<ProjectAiReport> findByProjectIdAndOwnerIdAndReportType(
      UUID projectId, String ownerId, String reportType);

  /**
   * Deletes the persisted AI report matching a specific project, owner, and report type.
   *
   * <p>Used to invalidate or replace a single cached AI report type without affecting other reports
   * belonging to the project. Spring Data JPA derives a delete query scoped by {@code projectId},
   * {@code ownerId}, and {@code reportType}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   * @param reportType discriminator identifying the AI report category to remove
   */
  void deleteByProjectIdAndOwnerIdAndReportType(UUID projectId, String ownerId, String reportType);

  /**
   * Deletes all persisted AI reports belonging to a specific project and owner.
   *
   * <p>Used during project deletion or full AI state reset to clean up every report associated with
   * the project. Spring Data JPA derives a delete query filtered by {@code projectId} and {@code
   * ownerId}.
   *
   * @param projectId unique identifier of the shed project
   * @param ownerId identifier of the user who owns the project
   */
  void deleteByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
