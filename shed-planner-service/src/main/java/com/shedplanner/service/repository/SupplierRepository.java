package com.shedplanner.service.repository;

import com.shedplanner.service.domain.Supplier;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SupplierRepository extends JpaRepository<Supplier, UUID> {

  List<Supplier> findAllByOrderByNameAsc();

  boolean existsByName(String name);

  Optional<Supplier> findByName(String name);
}
