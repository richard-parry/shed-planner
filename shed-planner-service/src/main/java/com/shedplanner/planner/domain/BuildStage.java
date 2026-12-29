package com.shedplanner.planner.domain;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "build_stages")
@Getter
@Setter
@NoArgsConstructor
public class BuildStage {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false)
  private ShedProject project;

  @Column(name = "stage_order", nullable = false)
  private int stageOrder;

  @Column(nullable = false, length = 150)
  private String title;

  @Column(nullable = false, length = 32_000)
  private String instructions;

  @OneToMany(mappedBy = "stage", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<StageMaterial> materials = new ArrayList<>();

  @OneToMany(mappedBy = "stage", cascade = CascadeType.ALL, orphanRemoval = true)
  private List<StageDiagram> diagrams = new ArrayList<>();

  public BuildStage(int stageOrder, String title, String instructions) {
    this.stageOrder = stageOrder;
    this.title = title;
    this.instructions = instructions;
  }

  /**
   * Returns an unmodifiable view of the materials assigned to this build stage.
   *
   * <p>Wraps the JPA-managed {@code materials} list with {@link Collections#unmodifiableList(List)}
   * so callers cannot mutate the persistent collection directly without going through {@link
   * #addMaterial(StageMaterial)}.
   *
   * @return an unmodifiable {@code List} of {@link StageMaterial} entities for this stage
   */
  public List<StageMaterial> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  /**
   * Associates a stage material with this build stage and appends it to the materials collection.
   *
   * <p>Synchronizes both sides of the bidirectional JPA relationship by setting {@code
   * material.setStage(this)} before adding {@code material} to {@code this.materials}.
   *
   * @param material the {@link StageMaterial} entity to attach to this build stage
   */
  public void addMaterial(StageMaterial material) {
    material.setStage(this);
    this.materials.add(material);
  }

  /**
   * Returns an unmodifiable view of the technical diagrams associated with this build stage.
   *
   * <p>Wraps the JPA-managed {@code diagrams} list with {@link Collections#unmodifiableList(List)}
   * so callers inspect stage diagrams without bypassing {@link #addDiagram(StageDiagram)}.
   *
   * @return an unmodifiable {@code List} of {@link StageDiagram} entities for this stage
   */
  public List<StageDiagram> getDiagrams() {
    return Collections.unmodifiableList(diagrams);
  }

  /**
   * Associates a stage diagram with this build stage and appends it to the diagrams collection.
   *
   * <p>Synchronizes both sides of the bidirectional JPA relationship by calling {@code
   * diagram.setStage(this)} before adding {@code diagram} to {@code this.diagrams}.
   *
   * @param diagram the {@link StageDiagram} entity to attach to this build stage
   */
  public void addDiagram(StageDiagram diagram) {
    diagram.setStage(this);
    this.diagrams.add(diagram);
  }
}
