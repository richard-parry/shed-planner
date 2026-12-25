package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.ShedProject;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShedProjectRepository extends JpaRepository<ShedProject, UUID> {

  List<ShedProject> findByOwnerIdOrderByCreatedAtDesc(String ownerId);

  Optional<ShedProject> findByIdAndOwnerId(UUID id, String ownerId);
}
