package com.shedplanner.service.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "suppliers")
@Getter
@Setter
@NoArgsConstructor
public class Supplier {

  @Id
  @GeneratedValue(strategy = GenerationType.UUID)
  private UUID id;

  @Column(nullable = false, unique = true, length = 150)
  private String name;

  @Column(nullable = false, length = 40)
  private String category;

  @Column(length = 255)
  private String website;

  @Column(length = 500)
  private String notes;

  public Supplier(String name, String category, String website, String notes) {
    this.name = name;
    this.category = category;
    this.website = website;
    this.notes = notes;
  }
}
