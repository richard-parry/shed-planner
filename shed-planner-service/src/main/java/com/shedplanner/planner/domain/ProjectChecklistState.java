package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "project_checklist_states",
    uniqueConstraints =
        @UniqueConstraint(
            name = "uk_project_checklist_item",
            columnNames = {"project_id", "item_key"}))
@Getter
@Setter
@NoArgsConstructor
public class ProjectChecklistState {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "item_key", nullable = false, length = 80)
  private String itemKey;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  public ProjectChecklistState(UUID projectId, String ownerId, String itemKey, Instant updatedAt) {
    this.projectId = projectId;
    this.ownerId = ownerId;
    this.itemKey = itemKey;
    this.updatedAt = updatedAt;
  }
}
