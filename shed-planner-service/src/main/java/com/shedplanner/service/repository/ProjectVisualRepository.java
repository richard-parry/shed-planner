package com.shedplanner.service.repository;

import com.shedplanner.service.domain.ProjectVisual;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectVisualRepository extends JpaRepository<ProjectVisual, UUID> {

  Optional<ProjectVisual> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
