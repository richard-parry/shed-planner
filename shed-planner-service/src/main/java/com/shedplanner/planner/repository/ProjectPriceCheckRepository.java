package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectPriceCheck;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectPriceCheckRepository extends JpaRepository<ProjectPriceCheck, UUID> {

  Optional<ProjectPriceCheck> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
