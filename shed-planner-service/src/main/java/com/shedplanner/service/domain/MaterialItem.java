package com.shedplanner.service.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "material_items")
@Getter
@Setter
@NoArgsConstructor
public class MaterialItem {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "project_id", nullable = false)
  private ShedProject project;

  @Column(nullable = false, length = 150)
  private String name;

  @Column(nullable = false, precision = 10, scale = 2)
  private BigDecimal quantity;

  @Column(nullable = false, length = 40)
  private String unit;

  @Column(name = "estimated_cost", nullable = false, precision = 12, scale = 2)
  private BigDecimal estimatedCost;

  @Column(name = "suggested_supplier", nullable = false, length = 150)
  private String suggestedSupplier;

  public MaterialItem(
      String name,
      BigDecimal quantity,
      String unit,
      BigDecimal estimatedCost,
      String suggestedSupplier) {
    this.name = name;
    this.quantity = quantity;
    this.unit = unit;
    this.estimatedCost = estimatedCost;
    this.suggestedSupplier = suggestedSupplier;
  }
}
