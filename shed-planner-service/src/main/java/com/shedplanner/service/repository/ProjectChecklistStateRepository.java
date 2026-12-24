package com.shedplanner.service.repository;

import com.shedplanner.service.domain.ProjectChecklistState;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectChecklistStateRepository
    extends JpaRepository<ProjectChecklistState, UUID> {

  List<ProjectChecklistState> findByProjectIdAndOwnerId(UUID projectId, String ownerId);

  Optional<ProjectChecklistState> findByProjectIdAndOwnerIdAndItemKey(
      UUID projectId, String ownerId, String itemKey);

  void deleteByProjectIdAndOwnerIdAndItemKey(UUID projectId, String ownerId, String itemKey);
}
