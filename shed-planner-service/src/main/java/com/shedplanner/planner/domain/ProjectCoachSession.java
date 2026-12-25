package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "project_coach_sessions")
@Getter
@Setter
@NoArgsConstructor
public class ProjectCoachSession {

  @Id
  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "model_name", nullable = false, length = 64)
  private String modelName;

  @Column(name = "last_interaction_id", length = 255)
  private String lastInteractionId;

  @Lob
  @Column(name = "messages_json", nullable = false)
  private String messagesJson;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public ProjectCoachSession(UUID projectId, String ownerId) {
    this.projectId = projectId;
    this.ownerId = ownerId;
  }
}
