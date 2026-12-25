package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectVisual;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectVisualRepository extends JpaRepository<ProjectVisual, UUID> {

  Optional<ProjectVisual> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
