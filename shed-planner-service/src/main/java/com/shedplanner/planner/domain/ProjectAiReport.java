package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(
    name = "project_ai_reports",
    uniqueConstraints = @UniqueConstraint(columnNames = {"project_id", "owner_id", "report_type"}))
@Getter
@Setter
@NoArgsConstructor
public class ProjectAiReport {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "report_type", nullable = false, length = 48)
  private String reportType;

  @Column(name = "provider_name", nullable = false, length = 32)
  private String providerName;

  @Column(name = "model_name", nullable = false, length = 96)
  private String modelName;

  @Lob
  @Column(name = "payload_json", nullable = false)
  private String payloadJson;

  @Column(name = "generated_at", nullable = false)
  private Instant generatedAt;

  public ProjectAiReport(
      UUID projectId,
      String ownerId,
      String reportType,
      String providerName,
      String modelName,
      String payloadJson,
      Instant generatedAt) {
    this.projectId = projectId;
    this.ownerId = ownerId;
    this.reportType = reportType;
    this.providerName = providerName;
    this.modelName = modelName;
    this.payloadJson = payloadJson;
    this.generatedAt = generatedAt;
  }
}
