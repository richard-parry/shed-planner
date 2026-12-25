package com.shedplanner.planner.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "stage_diagrams")
@Getter
@Setter
@NoArgsConstructor
public class StageDiagram {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "stage_id", nullable = false)
  private BuildStage stage;

  @Column(nullable = false, length = 150)
  private String title;

  @Column(nullable = false, length = 40)
  private String format;

  @Column(name = "content_ref", nullable = false, length = 32_000)
  private String contentRef;

  public StageDiagram(String title, String format, String contentRef) {
    this.title = title;
    this.format = format;
    this.contentRef = contentRef;
  }
}
