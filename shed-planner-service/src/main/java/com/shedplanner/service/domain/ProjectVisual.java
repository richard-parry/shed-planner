package com.shedplanner.service.domain;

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
@Table(name = "project_visuals")
@Getter
@Setter
@NoArgsConstructor
public class ProjectVisual {

  @Id
  @Column(name = "project_id", nullable = false)
  private UUID projectId;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(name = "mime_type", nullable = false, length = 64)
  private String mimeType;

  @Lob
  @Column(name = "image_base64", nullable = false)
  private String imageBase64;

  @Column(name = "setting_note", nullable = false, length = 300)
  private String settingNote;

  @Column(name = "aspect_ratio", nullable = false, length = 16)
  private String aspectRatio;

  @Column(name = "model_name", nullable = false, length = 64)
  private String modelName;

  @Column(name = "prompt_used", nullable = false, length = 2000)
  private String promptUsed;

  @Column(name = "generated_at", nullable = false)
  private Instant generatedAt;

  public ProjectVisual(
      UUID projectId,
      String ownerId,
      String mimeType,
      String imageBase64,
      String settingNote,
      String aspectRatio,
      String modelName,
      String promptUsed,
      Instant generatedAt) {
    this.projectId = projectId;
    this.ownerId = ownerId;
    this.mimeType = mimeType;
    this.imageBase64 = imageBase64;
    this.settingNote = settingNote;
    this.aspectRatio = aspectRatio;
    this.modelName = modelName;
    this.promptUsed = promptUsed;
    this.generatedAt = generatedAt;
  }
}
