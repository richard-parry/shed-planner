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

  public List<StageMaterial> getMaterials() {
    return Collections.unmodifiableList(materials);
  }

  public void addMaterial(StageMaterial material) {
    material.setStage(this);
    this.materials.add(material);
  }

  public List<StageDiagram> getDiagrams() {
    return Collections.unmodifiableList(diagrams);
  }

  public void addDiagram(StageDiagram diagram) {
    diagram.setStage(this);
    this.diagrams.add(diagram);
  }
}
