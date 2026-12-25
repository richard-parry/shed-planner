package com.shedplanner.planner.service;

import com.shedplanner.planner.config.YamlLookupLoader;
import com.shedplanner.planner.dto.ChecklistItemDto;
import com.shedplanner.planner.service.QuickJackLookupData.LoadAssumptions;
import com.shedplanner.planner.service.QuickJackLookupData.PlateTier;
import com.shedplanner.planner.service.ShedCalculationResult.QuickJackSpec;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Pure calculator for the QuickJack Pro (Soft Surfaces) adjustable shed base system, loading load
 * assumptions and bearing plate tiers from {@code lookups/quickjack-config.yml}.
 */
final class QuickJackPlanCalculator {

  static final String KEY_PILE = "quickjack_screw_pile";
  static final String KEY_CORNER_BRACKET = "quickjack_corner_bracket";
  static final String KEY_T_BRACKET = "quickjack_t_bracket";
  static final String KEY_CROSS_BRACKET = "quickjack_cross_bracket";
  static final String KEY_PLATE_6IN = "quickjack_plate_6in";
  static final String KEY_PLATE_8IN = "quickjack_plate_8in";
  static final String KEY_PLATE_10IN = "quickjack_plate_10in";
  static final String KEY_PLATE_12IN = "quickjack_plate_12in";

  static final AtomicReference<QuickJackLookupData> DATA =
      new AtomicReference<>(
          YamlLookupLoader.loadClasspath(
              "lookups/quickjack-config.yml", QuickJackLookupData.class));

  private QuickJackPlanCalculator() {}

  static QuickJackSpec calculate(
      ShedParameters params,
      double floorAreaM2,
      double netWallAreaM2,
      double roofAreaM2,
      int rows,
      int cols) {
    int safeRows = Math.max(2, rows);
    int safeCols = Math.max(2, cols);
    int totalJacks = safeRows * safeCols;
    int cornerBrackets = 4;
    int tBrackets = 2 * (safeCols - 2) + 2 * (safeRows - 2);
    int crossBrackets = (safeRows - 2) * (safeCols - 2);

    QuickJackLookupData lookup = DATA.get();
    double totalLoadKg =
        estimateTotalLoadKg(lookup.loads(), params, floorAreaM2, netWallAreaM2, roofAreaM2);
    double loadPerJackKg = totalLoadKg / totalJacks;
    List<PlateTier> plates = lookup.basePlates();
    PlateTier plate = selectBasePlate(plates, loadPerJackKg);
    int largestMaxKg = plates.get(plates.size() - 1).maxKg();
    boolean exceedsCapacity = loadPerJackKg > largestMaxKg;

    return new QuickJackSpec(
        totalJacks,
        safeRows,
        safeCols,
        cornerBrackets,
        tBrackets,
        crossBrackets,
        totalLoadKg,
        loadPerJackKg,
        plate.key(),
        plate.label(),
        plate.inches(),
        plate.mm(),
        plate.maxKg(),
        exceedsCapacity);
  }

  private static double estimateTotalLoadKg(
      LoadAssumptions loads,
      ShedParameters params,
      double floorAreaM2,
      double netWallAreaM2,
      double roofAreaM2) {
    double floorDeadPerM2 =
        params.usesFlooringBoards22mm() ? loads.floorDead22mmKgM2() : loads.floorDead18mmKgM2();
    String lowerClad = params.cladding().toLowerCase(Locale.ROOT);
    double wallDeadPerM2 =
        lowerClad.contains("log")
            ? loads.wallDeadLogKgM2()
            : lowerClad.contains("metal") ? loads.wallDeadMetalKgM2() : loads.wallDeadTimberKgM2();
    String lowerRoof = params.roofingMaterial().toLowerCase(Locale.ROOT);
    double roofDeadPerM2 =
        lowerRoof.contains("shingle") ? loads.roofDeadShingleKgM2() : loads.roofDeadDefaultKgM2();

    double deadLoad =
        floorAreaM2 * floorDeadPerM2 + netWallAreaM2 * wallDeadPerM2 + roofAreaM2 * roofDeadPerM2;
    double liveLoad =
        floorAreaM2 * loads.liveFloorLoadKgM2() + roofAreaM2 * loads.roofSnowLoadKgM2();
    return deadLoad + liveLoad;
  }

  private static PlateTier selectBasePlate(List<PlateTier> plates, double loadPerJackKg) {
    for (PlateTier tier : plates) {
      if (loadPerJackKg <= tier.maxKg()) {
        return tier;
      }
    }
    return plates.get(plates.size() - 1);
  }

  static void addChecklistGotchas(
      List<ChecklistItemDto> items, String category, ShedCalculationResult calc, Set<String> done) {
    QuickJackSpec spec = calc.quickJackSpec();
    items.add(
        new ChecklistItemDto(
            "base_quickjack_utilities",
            category,
            "Check for underground services first",
            "Scan the footprint for buried drains, water pipes, gas lines, or armoured cables"
                + " before driving QuickJack screw piles.",
            true,
            done.contains("base_quickjack_utilities")));
    if (spec != null) {
      String plateDetail =
          spec.exceedsPlateCapacity()
              ? String.format(
                  Locale.ROOT,
                  "WARNING: ~%.0f kg/jack exceeds the 12\" (300mm) plate limit (%d kg). Add"
                      + " extra jacks or switch to More Ground Supports.",
                  spec.loadPerJackKg(),
                  spec.maxLoadPerJackKg())
              : String.format(
                  Locale.ROOT,
                  "Fit %s bearing plates on all %d jacks to carry ~%.0f kg/jack (max %d kg rated).",
                  spec.basePlateLabel(),
                  spec.totalJacks(),
                  spec.loadPerJackKg(),
                  spec.maxLoadPerJackKg());
      items.add(
          new ChecklistItemDto(
              "base_quickjack_plates",
              category,
              String.format(
                  Locale.ROOT,
                  "Use %s on all %d QuickJack units",
                  spec.basePlateLabel(),
                  spec.totalJacks()),
              plateDetail,
              true,
              done.contains("base_quickjack_plates")));
    }
    items.add(
        new ChecklistItemDto(
            "base_quickjack_frame",
            category,
            "Bolt brackets directly to 47mm (2in) C24 frame",
            "Fix Corner, T-Bracket, and Cross Plate brackets squarely onto treated 47mm (2in)"
                + " joists and keep within the 200mm (8in) height adjustment travel.",
            true,
            done.contains("base_quickjack_frame")));
  }
}
