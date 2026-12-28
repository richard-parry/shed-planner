package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.BuildStage;
import com.shedplanner.planner.domain.CatalogMaterial;
import com.shedplanner.planner.domain.MaterialItem;
import com.shedplanner.planner.domain.ShedProject;
import com.shedplanner.planner.domain.StageMaterial;
import com.shedplanner.planner.service.CatalogDefaultsData.SeedMaterial;
import com.shedplanner.planner.service.ShedCalculationResult.StockLengthAllocation;
import com.shedplanner.planner.service.ShedCalculationResult.TimberFramePlan;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.Map;

/** Resolves catalog pricing and supplier details using {@code lookups/catalog-defaults.yml}. */
final class PlanMaterialResolver {

  private static final String DEFAULT_FALLBACK_SUPPLIER = "Travis Perkins";

  static final String KEY_MOT_SUBBASE = "mot_type1_subbase";
  static final String KEY_STRUCTURAL_SCREWS = "wood_screws_structural";

  private PlanMaterialResolver() {}

  static BigDecimal addItem(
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
    return estimatedCost;
  }

  @SuppressWarnings("PMD.AvoidInstantiatingObjectsInLoops")
  static BigDecimal addTimberPlanItems(
      ShedProject project,
      BuildStage stage,
      Map<String, CatalogMaterial> catalog,
      String materialKey,
      TimberFramePlan timberPlan,
      int fallbackLinearMeters) {
    if (timberPlan != null && !timberPlan.stockAllocations().isEmpty()) {
      ResolvedMaterial resolved = resolveMaterial(catalog, materialKey);
      BigDecimal total = BigDecimal.ZERO;
      for (StockLengthAllocation alloc : timberPlan.stockAllocations()) {
        String lenLabel = String.format(Locale.ROOT, "%.1fm", alloc.stockLengthMm() / 1000.0);
        String itemName = resolved.name() + " (" + lenLabel + " lengths)";
        BigDecimal unitPerLength =
            resolved
                .unitCost()
                .multiply(BigDecimal.valueOf(alloc.stockLengthMm()))
                .divide(BigDecimal.valueOf(1000), 2, RoundingMode.HALF_UP);
        BigDecimal qty = BigDecimal.valueOf(alloc.count());
        BigDecimal lineCost = unitPerLength.multiply(qty).setScale(2, RoundingMode.HALF_UP);
        mergeProjectMaterial(project, itemName, qty, "lengths", lineCost, resolved.supplier());
        if (stage != null) {
          stage.addMaterial(new StageMaterial(itemName, qty, "lengths"));
        }
        total = total.add(lineCost);
      }
      return total;
    }
    if (fallbackLinearMeters > 0) {
      return addItem(
          project, stage, catalog, materialKey, BigDecimal.valueOf(fallbackLinearMeters));
    }
    return BigDecimal.ZERO;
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
    if (lower.contains("shiplap")) {
      return "cladding_shiplap";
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
    SeedMaterial fallback = CatalogDataSeeder.defaults().findMaterial(key);
    if (fallback != null) {
      return new ResolvedMaterial(
          fallback.displayName(),
          fallback.unit(),
          new BigDecimal(fallback.unitCost()),
          fallback.supplierName());
    }
    return new ResolvedMaterial(key, "units", BigDecimal.TEN, DEFAULT_FALLBACK_SUPPLIER);
  }

  private record ResolvedMaterial(String name, String unit, BigDecimal unitCost, String supplier) {}
}
