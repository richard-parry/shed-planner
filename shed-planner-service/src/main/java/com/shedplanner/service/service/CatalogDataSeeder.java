package com.shedplanner.service.service;

import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.Supplier;
import com.shedplanner.service.repository.CatalogMaterialRepository;
import com.shedplanner.service.repository.SupplierRepository;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Seeds default UK building material and consumable suppliers and catalog items idempotently on
 * startup. Located in the service package to respect ArchUnit layering rules.
 */
@Component
@RequiredArgsConstructor
public class CatalogDataSeeder implements ApplicationRunner {

  private static final String TRAVIS_PERKINS = "Travis Perkins";
  private static final String JEWSON = "Jewson";
  private static final String GROUNDSCREW_UK = "GroundScrew UK";
  private static final String SCREWFIX = "Screwfix";
  private static final String TOOLSTATION = "Toolstation";

  private static final String BUILDING = CatalogService.CATEGORY_BUILDING_MATERIAL;
  private static final String CONSUMABLE = CatalogService.CATEGORY_CONSUMABLE;

  private static final List<SeedSupplier> SEED_SUPPLIERS =
      List.of(
          new SeedSupplier(
              TRAVIS_PERKINS,
              BUILDING,
              "https://www.travisperkins.co.uk",
              "UK structural C24 timber, OSB3 sheets, concrete & aggregates"),
          new SeedSupplier(
              JEWSON,
              BUILDING,
              "https://www.jewson.co.uk",
              "Timber cladding, 22mm P5 flooring boards, and roofing coverings"),
          new SeedSupplier(
              GROUNDSCREW_UK,
              BUILDING,
              "https://www.groundscrewuk.com",
              "Galvanised helical ground screws and foundation pier brackets"),
          new SeedSupplier(
              SCREWFIX,
              CONSUMABLE,
              "https://www.screwfix.com",
              "Structural screws, joist hangers, cladding nails, and breather membranes"),
          new SeedSupplier(
              TOOLSTATION,
              CONSUMABLE,
              "https://www.toolstation.com",
              "Damp proof course, roofing adhesives, clout nails, and sealants"));

  private static final List<SeedMaterial> SEED_MATERIALS =
      List.of(
          new SeedMaterial(
              "concrete_mix", "Ready-Mix Concrete (C25)", BUILDING, "m3", "145.00", TRAVIS_PERKINS),
          new SeedMaterial(
              "paving_slab_600",
              "600x600mm Concrete Paving Slabs",
              BUILDING,
              "slabs",
              "6.50",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "plastic_grid_500",
              "500x500mm Interlocking Plastic Base Grids",
              BUILDING,
              "grids",
              "7.50",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "mot_type1_subbase",
              "MOT Type 1 Compacted Sub-Base",
              BUILDING,
              "tonnes",
              "68.00",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "sharp_sand",
              "Sharp Sand Bedding Layer",
              BUILDING,
              "tonnes",
              "62.00",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "pea_gravel",
              "20mm Drainage Pea Gravel",
              BUILDING,
              "tonnes",
              "72.00",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "ground_screw",
              "Galvanised Ground Screw (750mm)",
              BUILDING,
              "screws",
              "26.00",
              GROUNDSCREW_UK),
          new SeedMaterial(
              "foundation_pillar",
              "Concrete Pier Block / Support Pillar",
              BUILDING,
              "pillars",
              "14.50",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "bearer_timber_100x100",
              "100x100mm Treated Timber Bearer Beam",
              BUILDING,
              "m",
              "7.80",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x47",
              "47x47mm (2x2) Treated Framing Timber",
              BUILDING,
              "m",
              "2.10",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x75",
              "47x75mm (2x3) C24 Treated Timber",
              BUILDING,
              "m",
              "2.85",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x100",
              "47x100mm (2x4) C24 Treated Timber",
              BUILDING,
              "m",
              "3.60",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x125",
              "47x125mm (2x5) C24 Treated Timber",
              BUILDING,
              "m",
              "4.40",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x150",
              "47x150mm (2x6) C24 Treated Timber",
              BUILDING,
              "m",
              "5.20",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x175",
              "47x175mm (2x7) C24 Treated Timber",
              BUILDING,
              "m",
              "6.10",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x200",
              "47x200mm (2x8) C24 Treated Timber",
              BUILDING,
              "m",
              "7.10",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "timber_c24_47x225",
              "47x225mm (2x9) C24 Treated Timber",
              BUILDING,
              "m",
              "8.20",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "osb3_18mm",
              "18mm OSB3 Structural Sheet (2440x1220mm)",
              BUILDING,
              "sheets",
              "28.50",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "flooring_22mm",
              "22mm P5 T&G Flooring Board (2400x600mm)",
              BUILDING,
              "boards",
              "15.50",
              JEWSON),
          new SeedMaterial(
              "osb3_9mm",
              "9mm OSB3 Wall Sheathing Sheet (2440x1220mm)",
              BUILDING,
              "sheets",
              "17.50",
              TRAVIS_PERKINS),
          new SeedMaterial(
              "cladding_feather_board",
              "Feather Edge Timber Cladding (125x22mm)",
              BUILDING,
              "m2",
              "22.00",
              JEWSON),
          new SeedMaterial(
              "cladding_tongue_groove",
              "Tongue & Groove Shiplap Cladding (120x19mm)",
              BUILDING,
              "m2",
              "28.00",
              JEWSON),
          new SeedMaterial(
              "cladding_log",
              "Loglap Interlocking Cladding (125x22mm)",
              BUILDING,
              "m2",
              "32.00",
              JEWSON),
          new SeedMaterial(
              "cladding_metal",
              "Box Profile Metal Cladding Sheet",
              BUILDING,
              "m2",
              "24.00",
              JEWSON),
          new SeedMaterial(
              "roofing_felt",
              "Heavy-Duty Bitumen Roofing Felt (10m x 1m)",
              BUILDING,
              "rolls",
              "34.00",
              JEWSON),
          new SeedMaterial(
              "roofing_epdm", "1.2mm EPDM Rubber Roof Membrane", BUILDING, "m2", "16.50", JEWSON),
          new SeedMaterial(
              "roofing_metal", "Box Profile Metal Roof Sheet", BUILDING, "m2", "26.00", JEWSON),
          new SeedMaterial(
              "roofing_felt_shingles",
              "Bitumen Felt Roof Shingles (3m2 pack)",
              BUILDING,
              "packs",
              "32.00",
              JEWSON),
          new SeedMaterial(
              "roofing_liquid",
              "Liquid Waterproof Roof Coating (5L tin)",
              BUILDING,
              "tins",
              "45.00",
              JEWSON),
          new SeedMaterial(
              "dpc_roll",
              "Damp Proof Course (DPC) 150mm x 30m",
              CONSUMABLE,
              "rolls",
              "11.50",
              TOOLSTATION),
          new SeedMaterial(
              "breather_membrane",
              "Breathable Wall Membrane (1.5m x 25m)",
              CONSUMABLE,
              "rolls",
              "42.00",
              SCREWFIX),
          new SeedMaterial(
              "wood_screws_structural",
              "Exterior Structural Wood Screws (Box of 100)",
              CONSUMABLE,
              "boxes",
              "14.50",
              SCREWFIX),
          new SeedMaterial(
              "cladding_nails",
              "Stainless Annular Ring Cladding Nails (1kg)",
              CONSUMABLE,
              "packs",
              "12.00",
              SCREWFIX),
          new SeedMaterial(
              "joist_hangers",
              "Galvanised Timber Joist Hangers",
              CONSUMABLE,
              "hangers",
              "2.20",
              SCREWFIX),
          new SeedMaterial(
              "roof_consumables",
              "Roofing Adhesive, Clout Nails & Sealant Kit",
              CONSUMABLE,
              "kits",
              "24.00",
              TOOLSTATION));

  private final SupplierRepository supplierRepository;
  private final CatalogMaterialRepository catalogMaterialRepository;

  @Override
  @Transactional
  public void run(ApplicationArguments args) {
    seedDefaults();
  }

  @Transactional
  public void seedDefaults() {
    SEED_SUPPLIERS.forEach(this::ensureSupplier);
    SEED_MATERIALS.forEach(this::ensureMaterial);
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

  private record SeedSupplier(String name, String category, String website, String notes) {}

  private record SeedMaterial(
      String materialKey,
      String displayName,
      String category,
      String unit,
      String unitCost,
      String supplierName) {}
}
