package com.shedplanner.service.service;

import com.shedplanner.service.domain.BuildStage;
import com.shedplanner.service.domain.CatalogMaterial;
import com.shedplanner.service.domain.MaterialItem;
import com.shedplanner.service.domain.ShedProject;
import com.shedplanner.service.domain.StageMaterial;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;

/** Resolves catalog pricing and supplier details with sensible UK defaults. */
final class PlanMaterialResolver {

  private static final String TRAVIS_PERKINS = "Travis Perkins";
  private static final String JEWSON = "Jewson";
  private static final String GROUNDSCREW_UK = "GroundScrew UK";
  private static final String SCREWFIX = "Screwfix";
  private static final String TOOLSTATION = "Toolstation";

  static final String KEY_MOT_SUBBASE = "mot_type1_subbase";
  static final String KEY_STRUCTURAL_SCREWS = "wood_screws_structural";

  private static final Map<String, FallbackSpec> FALLBACK_CATALOG = createFallbackCatalog();

  private PlanMaterialResolver() {}

  static void addItem(
      ShedProject project,
      BuildStage stage,
      Map<String, CatalogMaterial> catalog,
      String materialKey,
      BigDecimal quantity) {
    ResolvedMaterial resolved = resolveMaterial(catalog, materialKey);
    BigDecimal estimatedCost =
        quantity.multiply(resolved.unitCost()).setScale(2, RoundingMode.HALF_UP);
    mergeProjectMaterial(
        project, resolved.name(), quantity, resolved.unit(), estimatedCost, resolved.supplier());
    if (stage != null) {
      stage.addMaterial(new StageMaterial(resolved.name(), quantity, resolved.unit()));
    }
  }

  static StageMaterial toStageMaterial(
      Map<String, CatalogMaterial> catalog, String materialKey, BigDecimal quantity) {
    ResolvedMaterial resolved = resolveMaterial(catalog, materialKey);
    return new StageMaterial(resolved.name(), quantity, resolved.unit());
  }

  static String resolveCladdingKey(String cladding) {
    String lower = cladding.toLowerCase(Locale.ROOT);
    if (lower.contains("feather")) {
      return "cladding_feather_board";
    }
    if (lower.contains("log")) {
      return "cladding_log";
    }
    if (lower.contains("metal")) {
      return "cladding_metal";
    }
    return "cladding_tongue_groove";
  }

  static BigDecimal roundUpQuarter(double value) {
    double rounded = Math.max(0.25, Math.ceil(value * 4.0) / 4.0);
    return BigDecimal.valueOf(rounded).setScale(2, RoundingMode.HALF_UP);
  }

  private static void mergeProjectMaterial(
      ShedProject project,
      String name,
      BigDecimal quantity,
      String unit,
      BigDecimal estimatedCost,
      String supplier) {
    for (MaterialItem existing : project.getMaterials()) {
      if (existing.getName().equals(name) && existing.getUnit().equals(unit)) {
        existing.setQuantity(existing.getQuantity().add(quantity));
        existing.setEstimatedCost(existing.getEstimatedCost().add(estimatedCost));
        return;
      }
    }
    project.addMaterial(new MaterialItem(name, quantity, unit, estimatedCost, supplier));
  }

  private static ResolvedMaterial resolveMaterial(
      Map<String, CatalogMaterial> catalog, String key) {
    CatalogMaterial cm = catalog.get(key);
    if (cm != null) {
      return new ResolvedMaterial(
          cm.getDisplayName(), cm.getUnit(), cm.getUnitCost(), cm.getSupplier().getName());
    }
    FallbackSpec fallback = FALLBACK_CATALOG.get(key);
    if (fallback != null) {
      return new ResolvedMaterial(
          fallback.name(),
          fallback.unit(),
          new BigDecimal(fallback.unitCost()),
          fallback.supplier());
    }
    return new ResolvedMaterial(key, "units", BigDecimal.TEN, TRAVIS_PERKINS);
  }

  private static Map<String, FallbackSpec> createFallbackCatalog() {
    return Map.ofEntries(
        Map.entry(
            "concrete_mix",
            new FallbackSpec("Ready-Mix Concrete (C25)", "m3", "145.00", TRAVIS_PERKINS)),
        Map.entry(
            "paving_slab_600",
            new FallbackSpec("600x600mm Concrete Paving Slabs", "slabs", "6.50", TRAVIS_PERKINS)),
        Map.entry(
            "plastic_grid_500",
            new FallbackSpec(
                "500x500mm Interlocking Plastic Base Grids", "grids", "7.50", TRAVIS_PERKINS)),
        Map.entry(
            KEY_MOT_SUBBASE,
            new FallbackSpec("MOT Type 1 Compacted Sub-Base", "tonnes", "68.00", TRAVIS_PERKINS)),
        Map.entry(
            "sharp_sand",
            new FallbackSpec("Sharp Sand Bedding Layer", "tonnes", "62.00", TRAVIS_PERKINS)),
        Map.entry(
            "pea_gravel",
            new FallbackSpec("20mm Drainage Pea Gravel", "tonnes", "72.00", TRAVIS_PERKINS)),
        Map.entry(
            "ground_screw",
            new FallbackSpec("Galvanised Ground Screw (750mm)", "screws", "26.00", GROUNDSCREW_UK)),
        Map.entry(
            "foundation_pillar",
            new FallbackSpec(
                "Concrete Pier Block / Support Pillar", "pillars", "14.50", TRAVIS_PERKINS)),
        Map.entry(
            "bearer_timber_100x100",
            new FallbackSpec("100x100mm Treated Timber Bearer Beam", "m", "7.80", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x47",
            new FallbackSpec("47x47mm (2x2) Treated Framing Timber", "m", "2.10", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x75",
            new FallbackSpec("47x75mm (2x3) C24 Treated Timber", "m", "2.85", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x100",
            new FallbackSpec("47x100mm (2x4) C24 Treated Timber", "m", "3.60", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x125",
            new FallbackSpec("47x125mm (2x5) C24 Treated Timber", "m", "4.40", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x150",
            new FallbackSpec("47x150mm (2x6) C24 Treated Timber", "m", "5.20", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x175",
            new FallbackSpec("47x175mm (2x7) C24 Treated Timber", "m", "6.10", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x200",
            new FallbackSpec("47x200mm (2x8) C24 Treated Timber", "m", "7.10", TRAVIS_PERKINS)),
        Map.entry(
            "timber_c24_47x225",
            new FallbackSpec("47x225mm (2x9) C24 Treated Timber", "m", "8.20", TRAVIS_PERKINS)),
        Map.entry(
            "osb3_18mm",
            new FallbackSpec(
                "18mm OSB3 Structural Sheet (2440x1220mm)", "sheets", "28.50", TRAVIS_PERKINS)),
        Map.entry(
            "flooring_22mm",
            new FallbackSpec("22mm P5 T&G Flooring Board (2400x600mm)", "boards", "15.50", JEWSON)),
        Map.entry(
            "osb3_9mm",
            new FallbackSpec(
                "9mm OSB3 Wall Sheathing Sheet (2440x1220mm)", "sheets", "17.50", TRAVIS_PERKINS)),
        Map.entry(
            "cladding_feather_board",
            new FallbackSpec("Feather Edge Timber Cladding (125x22mm)", "m2", "22.00", JEWSON)),
        Map.entry(
            "cladding_tongue_groove",
            new FallbackSpec("Tongue & Groove Shiplap Cladding (120x19mm)", "m2", "28.00", JEWSON)),
        Map.entry(
            "cladding_log",
            new FallbackSpec("Loglap Interlocking Cladding (125x22mm)", "m2", "32.00", JEWSON)),
        Map.entry(
            "cladding_metal",
            new FallbackSpec("Box Profile Metal Cladding Sheet", "m2", "24.00", JEWSON)),
        Map.entry(
            "roofing_felt",
            new FallbackSpec(
                "Heavy-Duty Bitumen Roofing Felt (10m x 1m)", "rolls", "34.00", JEWSON)),
        Map.entry(
            "roofing_epdm",
            new FallbackSpec("1.2mm EPDM Rubber Roof Membrane", "m2", "16.50", JEWSON)),
        Map.entry(
            "roofing_metal",
            new FallbackSpec("Box Profile Metal Roof Sheet", "m2", "26.00", JEWSON)),
        Map.entry(
            "roofing_felt_shingles",
            new FallbackSpec("Bitumen Felt Roof Shingles (3m2 pack)", "packs", "32.00", JEWSON)),
        Map.entry(
            "roofing_liquid",
            new FallbackSpec("Liquid Waterproof Roof Coating (5L tin)", "tins", "45.00", JEWSON)),
        Map.entry(
            "dpc_roll",
            new FallbackSpec("Damp Proof Course (DPC) 150mm x 30m", "rolls", "11.50", TOOLSTATION)),
        Map.entry(
            "breather_membrane",
            new FallbackSpec("Breathable Wall Membrane (1.5m x 25m)", "rolls", "42.00", SCREWFIX)),
        Map.entry(
            KEY_STRUCTURAL_SCREWS,
            new FallbackSpec(
                "Exterior Structural Wood Screws (Box of 100)", "boxes", "14.50", SCREWFIX)),
        Map.entry(
            "cladding_nails",
            new FallbackSpec(
                "Stainless Annular Ring Cladding Nails (1kg)", "packs", "12.00", SCREWFIX)),
        Map.entry(
            "joist_hangers",
            new FallbackSpec("Galvanised Timber Joist Hangers", "hangers", "2.20", SCREWFIX)),
        Map.entry(
            "roof_consumables",
            new FallbackSpec(
                "Roofing Adhesive, Clout Nails & Sealant Kit", "kits", "24.00", TOOLSTATION)));
  }

  private record FallbackSpec(String name, String unit, String unitCost, String supplier) {}

  private record ResolvedMaterial(String name, String unit, BigDecimal unitCost, String supplier) {}
}
