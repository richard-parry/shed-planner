package com.shedplanner.planner.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "shed_projects")
@Getter
@Setter
@NoArgsConstructor
public class ShedProject {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "owner_id", nullable = false, length = 64)
  private String ownerId;

  @Column(nullable = false, length = 120)
  private String name;

  @Column(nullable = false, length = 1000)
  private String description;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "front_view_svg", length = 32_000)
  private String frontViewSvg;

  @Column(name = "side_view_svg", length = 32_000)
  private String sideViewSvg;

  @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<ProjectParameter> parameters = new ArrayList<>();

  @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<MaterialItem> materials = new ArrayList<>();

  @OneToMany(mappedBy = "project", cascade = CascadeType.ALL, orphanRemoval = true)
  @OrderBy("stageOrder ASC")
  private List<BuildStage> stages = new ArrayList<>();

  public ShedProject(
      String ownerId, String name, String description, Instant createdAt, Instant updatedAt) {
    this.ownerId = ownerId;
    this.name = name;
    this.description = description;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public List<ProjectParameter> getParameters() {
    return Collections.unmodifiableList(parameters);
  }

  public List<MaterialItem> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  public List<BuildStage> getStages() {
    return Collections.unmodifiableList(stages);
  }

  public void addParameter(ProjectParameter parameter) {
    parameter.setProject(this);
    this.parameters.add(parameter);
  }

  public void addMaterial(MaterialItem material) {
    material.setProject(this);
    this.materials.add(material);
  }

  public void addStage(BuildStage stage) {
    stage.setProject(this);
    this.stages.add(stage);
  }

  /**
   * Clears managed design collections in place so Hibernate orphan removal deletes stale rows
   * without replacing the PersistentBag references.
   */
  public void clearDesignData() {
    this.parameters.clear();
    this.materials.clear();
    this.stages.clear();
  }
}
