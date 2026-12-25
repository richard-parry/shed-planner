package com.shedplanner.planner.service;

import java.util.List;

/** Immutable representation of {@code lookups/quickjack-config.yml}. */
record QuickJackLookupData(LoadAssumptions loads, List<PlateTier> basePlates) {

  QuickJackLookupData {
    if (basePlates == null || basePlates.isEmpty()) {
      throw new IllegalStateException("QuickJack basePlates lookup must not be empty");
    }
    basePlates = List.copyOf(basePlates);
  }

  record LoadAssumptions(
      double floorDead18mmKgM2,
      double floorDead22mmKgM2,
      double wallDeadLogKgM2,
      double wallDeadMetalKgM2,
      double wallDeadTimberKgM2,
      double roofDeadShingleKgM2,
      double roofDeadDefaultKgM2,
      double liveFloorLoadKgM2,
      double roofSnowLoadKgM2) {}

  record PlateTier(String key, String label, int inches, int mm, int maxKg) {}
}
