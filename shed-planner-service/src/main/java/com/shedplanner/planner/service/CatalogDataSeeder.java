package com.shedplanner.planner.service;

import com.shedplanner.planner.config.YamlLookupLoader;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.Supplier;
import com.shedplanner.planner.repository.CatalogMaterialRepository;
import com.shedplanner.planner.repository.SupplierRepository;
import com.shedplanner.planner.service.CatalogDefaultsData.SeedMaterial;
import com.shedplanner.planner.service.CatalogDefaultsData.SeedSupplier;
import java.math.BigDecimal;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds default UK building material and consumable suppliers and catalog items idempotently on
 * startup from {@code lookups/catalog-defaults.yml}.
 */
@Component
@RequiredArgsConstructor
public class CatalogDataSeeder implements ApplicationRunner {

  static final AtomicReference<CatalogDefaultsData> CATALOG_DEFAULTS =
      new AtomicReference<>(
          YamlLookupLoader.loadClasspath(
              "lookups/catalog-defaults.yml", CatalogDefaultsData.class));

  private final SupplierRepository supplierRepository;
  private final CatalogMaterialRepository catalogMaterialRepository;

  static CatalogDefaultsData defaults() {
    return CATALOG_DEFAULTS.get();
  }

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    seedDefaults();
  }

  @Transactional
  public void seedDefaults() {
    CatalogDefaultsData data = CATALOG_DEFAULTS.get();
    data.suppliers().forEach(this::ensureSupplier);
    data.materials().forEach(this::ensureMaterial);
  }

  private Supplier ensureSupplier(SeedSupplier seed) {
    return supplierRepository
        .findByName(seed.name())
        .orElseGet(
            () ->
                supplierRepository.save(
                    new Supplier(seed.name(), seed.category(), seed.website(), seed.notes())));
  }

  private void ensureMaterial(SeedMaterial seed) {
    if (catalogMaterialRepository.existsByMaterialKey(seed.materialKey())) {
      return;
    }
    Supplier supplier =
        supplierRepository
            .findByName(seed.supplierName())
            .orElseThrow(
                () ->
                    new CatalogNotFoundException(
                        "Seed supplier not found: " + seed.supplierName()));
    catalogMaterialRepository.save(
        new CatalogMaterial(
            seed.materialKey(),
            seed.displayName(),
            seed.category(),
            seed.unit(),
            new BigDecimal(seed.unitCost()),
            supplier));
  }
}
