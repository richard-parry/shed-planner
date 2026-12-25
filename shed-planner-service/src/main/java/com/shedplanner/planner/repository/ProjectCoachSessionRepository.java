package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ProjectCoachSession;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProjectCoachSessionRepository extends JpaRepository<ProjectCoachSession, UUID> {

  Optional<ProjectCoachSession> findByProjectIdAndOwnerId(UUID projectId, String ownerId);
}
