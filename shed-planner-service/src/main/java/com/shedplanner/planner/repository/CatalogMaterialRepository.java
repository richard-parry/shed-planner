package com.shedplanner.planner.repository;

import com.shedplanner.planner.domain.CatalogMaterial;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogMaterialRepository extends JpaRepository<CatalogMaterial, UUID> {

  List<CatalogMaterial> findAllByOrderByDisplayNameAsc();

  Optional<CatalogMaterial> findByMaterialKey(String materialKey);

  boolean existsByMaterialKey(String materialKey);

  boolean existsBySupplierId(UUID supplierId);
}
