package com.shedplanner.planner.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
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

  @OneToMany(mappedBy = "projectVisual", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("viewOrder ASC")
  private List<ProjectVisualImage> views = new ArrayList<>();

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

  /**
   * Attaches a generated visual image view to this project visual and appends it to {@code views}.
   *
   * <p>Maintains the bidirectional JPA {@code @OneToMany} association by setting {@code
   * view.setProjectVisual(this)} before adding {@code view} to {@code this.views}.
   *
   * @param view the {@link ProjectVisualImage} child entity to add
   */
  public void addView(ProjectVisualImage view) {
    view.setProjectVisual(this);
    this.views.add(view);
  }

  /**
   * Replaces all child visual views in place while preserving the Hibernate-managed collection.
   *
   * <p>Clears {@code this.views} directly so JPA {@code orphanRemoval = true} deletes previous rows
   * without replacing the underlying collection instance, then attaches each entry in {@code
   * newViews} via {@link #addView(ProjectVisualImage)}.
   *
   * @param newViews the ordered list of {@link ProjectVisualImage} views to associate with this
   *     visual
   */
  public void replaceViews(List<ProjectVisualImage> newViews) {
    this.views.clear();
    for (ProjectVisualImage view : newViews) {
      addView(view);
    }
  }

  /**
   * Upserts a single visual view in place while preserving the Hibernate-managed collection.
   *
   * <p>When {@code resetExisting} is {@code true}, clears all existing child views before adding
   * {@code newView}; otherwise removes only any existing view sharing {@code newView.getViewKey()}
   * and appends {@code newView}.
   *
   * @param newView the {@link ProjectVisualImage} child entity to persist
   * @param resetExisting whether to remove all previously stored views first
   */
  public void upsertView(ProjectVisualImage newView, boolean resetExisting) {
    if (resetExisting) {
      this.views.clear();
    } else {
      this.views.removeIf(existing -> existing.getViewKey().equals(newView.getViewKey()));
    }
    addView(newView);
  }
}
