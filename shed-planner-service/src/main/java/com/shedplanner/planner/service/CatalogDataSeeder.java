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

  /**
   * Returns the cached immutable catalog defaults loaded from {@code lookups/catalog-defaults.yml}.
   *
   * <p>Used by fallback material resolution and startup seeding to avoid re-parsing the classpath
   * YAML lookup file. Reads the {@link AtomicReference} {@link #CATALOG_DEFAULTS}.
   *
   * @return the loaded {@link CatalogDefaultsData} instance
   */
  static CatalogDefaultsData defaults() {
    return CATALOG_DEFAULTS.get();
  }

  /**
   * Executes startup catalog seeding when the Spring Boot application starts.
   *
   * <p>Invoked automatically by Spring Boot via {@link ApplicationRunner}. Delegates to {@link
   * #seedDefaults()} inside a transaction to ensure default suppliers and materials exist.
   *
   * @param args application startup arguments (unused)
   */
  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    seedDefaults();
  }

  /**
   * Idempotently inserts all default suppliers and materials from {@link #CATALOG_DEFAULTS}.
   *
   * <p>Used at startup and by catalog reset/maintenance flows. Reads the cached defaults and
   * ensures every supplier is persisted via {@link #ensureSupplier(SeedSupplier)} before resolving
   * and inserting missing materials via {@link #ensureMaterial(SeedMaterial)}.
   */
  @Transactional
  public void seedDefaults() {
    CatalogDefaultsData data = CATALOG_DEFAULTS.get();
    data.suppliers().forEach(this::ensureSupplier);
    data.materials().forEach(this::ensureMaterial);
  }

  /**
   * Finds an existing supplier by name or persists a new one from seed data.
   *
   * <p>Used during catalog seeding to guarantee supplier records exist before materials reference
   * them. Queries {@code supplierRepository.findByName} and saves a new {@link Supplier} only when
   * absent.
   *
   * @param seed the seed supplier record loaded from {@code lookups/catalog-defaults.yml}
   * @return the existing or newly persisted {@link Supplier} entity
   */
  private Supplier ensureSupplier(SeedSupplier seed) {
    return supplierRepository
        .findByName(seed.name())
        .orElseGet(
            () ->
                supplierRepository.save(
                    new Supplier(seed.name(), seed.category(), seed.website(), seed.notes())));
  }

  /**
   * Inserts a default catalog material if its {@code materialKey} is not yet present.
   *
   * <p>Used during catalog seeding to avoid overwriting admin-edited material costs while adding
   * any newly introduced default items. Checks {@code
   * catalogMaterialRepository.existsByMaterialKey} for idempotency, looks up the owning {@link
   * Supplier} by name, and persists a new {@link CatalogMaterial}.
   *
   * @param seed the seed material record loaded from {@code lookups/catalog-defaults.yml}
   * @throws CatalogNotFoundException if the seed material's {@code supplierName} does not exist in
   *     {@code supplierRepository}
   */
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
