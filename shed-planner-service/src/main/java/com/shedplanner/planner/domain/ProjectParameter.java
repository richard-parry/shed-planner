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
@Table(name = "project_parameters")
@Getter
@Setter
@NoArgsConstructor
public class ProjectParameter {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false)
  private ShedProject project;

  @Column(name = "param_key", nullable = false, length = 80)
  private String paramKey;

  @Column(name = "param_value", nullable = false, length = 200)
  private String paramValue;

  @Column(length = 40)
  private String unit;

  public ProjectParameter(String paramKey, String paramValue, String unit) {
    this.paramKey = paramKey;
    this.paramValue = paramValue;
    this.unit = unit;
  }
}
