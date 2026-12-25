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
import java.math.BigDecimal;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "catalog_materials")
@Getter
@Setter
@NoArgsConstructor
public class CatalogMaterial {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(name = "material_key", nullable = false, unique = true, length = 80)
  private String materialKey;

  @Column(name = "display_name", nullable = false, length = 150)
  private String displayName;

  @Column(nullable = false, length = 40)
  private String category;

  @Column(nullable = false, length = 40)
  private String unit;

  @Column(name = "unit_cost", nullable = false, precision = 12, scale = 2)
  private BigDecimal unitCost;

  @ManyToOne(fetch = FetchType.EAGER, optional = false)
  @JoinColumn(name = "supplier_id", nullable = false)
  private Supplier supplier;

  public CatalogMaterial(
      String materialKey,
      String displayName,
      String category,
      String unit,
      BigDecimal unitCost,
      Supplier supplier) {
    this.materialKey = materialKey;
    this.displayName = displayName;
    this.category = category;
    this.unit = unit;
    this.unitCost = unitCost;
    this.supplier = supplier;
  }
}
