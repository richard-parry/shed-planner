package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "project_visual_images")
@Getter
@Setter
@NoArgsConstructor
public class ProjectVisualImage {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY)
  @JoinColumn(name = "project_id", nullable = false)
  private ProjectVisual projectVisual;

  @Column(name = "view_order", nullable = false)
  private int viewOrder;

  @Column(name = "view_key", nullable = false, length = 64)
  private String viewKey;

  @Column(name = "view_label", nullable = false, length = 120)
  private String viewLabel;

  @Column(name = "view_category", nullable = false, length = 32)
  private String viewCategory;

  @Column(name = "mime_type", nullable = false, length = 64)
  private String mimeType;

  @Lob
  @Column(name = "image_base64", nullable = false)
  private String imageBase64;

  @Column(name = "prompt_used", nullable = false, length = 2000)
  private String promptUsed;

  public ProjectVisualImage(
      int viewOrder,
      String viewKey,
      String viewLabel,
      String viewCategory,
      String mimeType,
      String imageBase64,
      String promptUsed) {
    this.viewOrder = viewOrder;
    this.viewKey = viewKey;
    this.viewLabel = viewLabel;
    this.viewCategory = viewCategory;
    this.mimeType = mimeType;
    this.imageBase64 = imageBase64;
    this.promptUsed = promptUsed;
  }
}
