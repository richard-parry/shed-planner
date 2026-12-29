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

  /**
   * Resolves a material from the catalog, merges its costed line item into the project, and
   * optionally attaches a material entry to a build stage.
   *
   * <p>Resolves pricing and supplier metadata via {@code resolveMaterial}, computes {@code quantity
   * * unitCost} rounded to 2 decimal places ({@code RoundingMode.HALF_UP}), merges the entry into
   * {@code project} via {@code mergeProjectMaterial}, and appends a {@code StageMaterial} to {@code
   * stage} when {@code stage} is non-null.
   *
   * @param project target shed project whose bill of materials is updated
   * @param stage optional build stage to receive the stage material entry, or {@code null}
   * @param catalog lookup map of catalog materials keyed by material key
   * @param materialKey catalog key identifying the material
   * @param quantity required quantity in the material's catalog unit
   * @return estimated line cost rounded to 2 decimal places
   */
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

  /**
   * Adds optimized stock-length timber allocations from a {@code TimberFramePlan} to the project
   * and build stage, or falls back to linear-meter pricing when allocations are unavailable.
   *
   * <p>When {@code timberPlan} has non-empty {@code stockAllocations()}, resolves the base timber
   * item, calculates per-length pricing as {@code unitCost * stockLengthMm / 1000} rounded to 2
   * decimal places, merges each {@code "lengths"} allocation into {@code project} (and {@code
   * stage} if non-null), and sums the resulting line costs. Otherwise delegates to {@code addItem}
   * when {@code fallbackLinearMeters > 0}, or returns {@code BigDecimal.ZERO}.
   *
   * @param project target shed project whose bill of materials is updated
   * @param stage optional build stage to receive the stage material entries, or {@code null}
   * @param catalog lookup map of catalog materials keyed by material key
   * @param materialKey catalog key for the base timber section
   * @param timberPlan computed stock-length allocation plan, may be {@code null}
   * @param fallbackLinearMeters linear meters to bill via {@code addItem} when no stock allocations
   *     exist
   * @return total estimated cost across all added timber items
   */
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

  /**
   * Resolves a catalog key into a standalone {@code StageMaterial} entry without mutating the
   * project's aggregate bill of materials.
   *
   * @param catalog lookup map of catalog materials keyed by material key
   * @param materialKey catalog key identifying the material
   * @param quantity quantity required for the build stage
   * @return resolved {@code StageMaterial} containing display name, quantity, and unit
   */
  static StageMaterial toStageMaterial(
      Map<String, CatalogMaterial> catalog, String materialKey, BigDecimal quantity) {
    ResolvedMaterial resolved = resolveMaterial(catalog, materialKey);
    return new StageMaterial(resolved.name(), quantity, resolved.unit());
  }

  /**
   * Maps a human-readable cladding description to its canonical catalog material key.
   *
   * <p>Normalizes {@code cladding} to lowercase using {@code Locale.ROOT} and checks for {@code
   * "feather"}, {@code "shiplap"}, {@code "log"}, and {@code "metal"}, defaulting to {@code
   * "cladding_tongue_groove"} when no specific match is found.
   *
   * @param cladding cladding type label configured on the shed project
   * @return catalog material key for the matched cladding type
   */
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

  /**
   * Rounds a floating-point quantity up to the nearest quarter unit ({@code 0.25}), clamping at a
   * minimum of {@code 0.25}.
   *
   * <p>Computes {@code Math.max(0.25, Math.ceil(value * 4.0) / 4.0)} and scales the resulting
   * {@code BigDecimal} to 2 decimal places with {@code RoundingMode.HALF_UP}.
   *
   * @param value raw calculated quantity
   * @return quantity rounded up to the next {@code 0.25} increment
   */
  static BigDecimal roundUpQuarter(double value) {
    double rounded = Math.max(0.25, Math.ceil(value * 4.0) / 4.0);
    return BigDecimal.valueOf(rounded).setScale(2, RoundingMode.HALF_UP);
  }

  /**
   * Merges a material line item into {@code project}, aggregating quantity and cost if an item with
   * the same name and unit already exists.
   *
   * <p>Scans {@code project.getMaterials()} for an existing entry matching both {@code name} and
   * {@code unit}; if found, increments its quantity and estimated cost in place, otherwise appends
   * a new {@code MaterialItem} with {@code supplier}.
   *
   * @param project target shed project
   * @param name display name of the material
   * @param quantity quantity to add
   * @param unit unit of measure
   * @param estimatedCost estimated cost to add
   * @param supplier suggested supplier name used when inserting a new line item
   */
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

  /**
   * Resolves material display name, unit, unit cost, and supplier from the live catalog with seeded
   * and hardcoded fallbacks.
   *
   * <p>Looks up {@code key} in {@code catalog} first; if absent, falls back to {@code
   * CatalogDataSeeder.defaults().findMaterial(key)}; if still missing, returns a default entry with
   * unit {@code "units"}, cost {@code BigDecimal.TEN}, and {@code DEFAULT_FALLBACK_SUPPLIER}.
   *
   * @param catalog lookup map of catalog materials keyed by material key
   * @param key catalog key to resolve
   * @return resolved material metadata tuple
   */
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
