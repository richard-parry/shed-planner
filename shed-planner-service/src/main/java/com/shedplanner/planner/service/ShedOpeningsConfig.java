package com.shedplanner.planner.service;

import java.util.List;

/** Grouped configuration for window count/type and optional manual per-opening wall placement. */
public record ShedOpeningsConfig(
    Integer explicitWindowCount,
    ShedWindowType windowType,
    boolean manualMode,
    List<ShedOpening> manualOpenings) {

  public static final String KEY_WINDOW_COUNT = "window_count";
  public static final String KEY_WINDOW_TYPE = "window_type";
  public static final String KEY_OPENINGS_MODE = "openings_mode";
  public static final String MODE_AUTO = "Auto";
  public static final String MODE_MANUAL = "Manual";
  public static final int MAX_WINDOWS = 4;

  public static final ShedOpeningsConfig DEFAULT =
      new ShedOpeningsConfig(null, ShedWindowType.FIXED, false, List.of());

  public ShedOpeningsConfig {
    if (explicitWindowCount != null) {
      explicitWindowCount = Math.max(0, Math.min(MAX_WINDOWS, explicitWindowCount));
    }
    windowType = windowType == null ? ShedWindowType.FIXED : windowType;
    manualOpenings = manualOpenings == null ? List.of() : List.copyOf(manualOpenings);
  }

  /**
   * Indicates whether manual per-opening wall placements should override automatic opening layout.
   *
   * <p>Returns {@code true} only when {@code manualMode} is enabled and {@code manualOpenings} is
   * non-empty.
   *
   * @return {@code true} if manual openings are active and present
   */
  public boolean hasActiveManualOpenings() {
    return manualMode && !manualOpenings.isEmpty();
  }
}
