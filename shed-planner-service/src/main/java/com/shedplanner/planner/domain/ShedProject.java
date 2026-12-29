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

  /**
   * Returns an unmodifiable view of the design parameters configured for this shed project.
   *
   * <p>Wraps the JPA-managed {@code parameters} list with {@link
   * Collections#unmodifiableList(List)} to prevent callers from mutating the collection outside
   * {@link #addParameter(ProjectParameter)} and {@link #clearDesignData()}.
   *
   * @return an unmodifiable {@code List} of {@link ProjectParameter} entries
   */
  public List<ProjectParameter> getParameters() {
    return Collections.unmodifiableList(parameters);
  }

  /**
   * Returns an unmodifiable view of the bill-of-materials items for this shed project.
   *
   * <p>Wraps the JPA-managed {@code materials} list with {@link Collections#unmodifiableList(List)}
   * so external callers cannot modify the collection directly without maintaining back-references.
   *
   * @return an unmodifiable {@code List} of {@link MaterialItem} entries
   */
  public List<MaterialItem> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  /**
   * Returns an unmodifiable view of the ordered build stages for this shed project.
   *
   * <p>Wraps the JPA-managed {@code stages} list (ordered by {@code stageOrder ASC}) with {@link
   * Collections#unmodifiableList(List)} to prevent direct collection mutations.
   *
   * @return an unmodifiable {@code List} of {@link BuildStage} entities
   */
  public List<BuildStage> getStages() {
    return Collections.unmodifiableList(stages);
  }

  /**
   * Associates a project parameter with this shed project and appends it to {@code parameters}.
   *
   * <p>Synchronizes both sides of the bidirectional JPA relationship by setting {@code
   * parameter.setProject(this)} prior to adding {@code parameter} to {@code this.parameters}.
   *
   * @param parameter the {@link ProjectParameter} entity to add to this project
   */
  public void addParameter(ProjectParameter parameter) {
    parameter.setProject(this);
    this.parameters.add(parameter);
  }

  /**
   * Associates a material item with this shed project and appends it to {@code materials}.
   *
   * <p>Synchronizes both sides of the bidirectional JPA relationship by setting {@code
   * material.setProject(this)} prior to adding {@code material} to {@code this.materials}.
   *
   * @param material the {@link MaterialItem} entity to add to this project
   */
  public void addMaterial(MaterialItem material) {
    material.setProject(this);
    this.materials.add(material);
  }

  /**
   * Associates a build stage with this shed project and appends it to {@code stages}.
   *
   * <p>Synchronizes both sides of the bidirectional JPA relationship by setting {@code
   * stage.setProject(this)} prior to adding {@code stage} to {@code this.stages}.
   *
   * @param stage the {@link BuildStage} entity to add to this project
   */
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
