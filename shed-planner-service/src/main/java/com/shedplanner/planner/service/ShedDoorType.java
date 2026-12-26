package com.shedplanner.planner.service;

/** Supported shed door styles with rough opening dimensions and optional hardware catalog keys. */
public enum ShedDoorType {
  SINGLE("Single Door", 850, 1900, null),
  DOUBLE("Double Doors", 1500, 1900, "door_hardware_double"),
  STABLE("Stable Door", 850, 1900, "door_hardware_stable");

  private final String label;
  private final int roughWidthMm;
  private final int roughHeightMm;
  private final String hardwareMaterialKey;

  ShedDoorType(String label, int roughWidthMm, int roughHeightMm, String hardwareMaterialKey) {
    this.label = label;
    this.roughWidthMm = roughWidthMm;
    this.roughHeightMm = roughHeightMm;
    this.hardwareMaterialKey = hardwareMaterialKey;
  }

  public String label() {
    return label;
  }

  public int roughWidthMm() {
    return roughWidthMm;
  }

  public int roughHeightMm() {
    return roughHeightMm;
  }

  public String hardwareMaterialKey() {
    return hardwareMaterialKey;
  }

  public boolean hasExtraHardware() {
    return hardwareMaterialKey != null;
  }

  public static ShedDoorType parse(String raw) {
    if (raw == null || raw.isBlank()) {
      return SINGLE;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (lower.contains("double")) {
      return DOUBLE;
    }
    if (lower.contains("stable")) {
      return STABLE;
    }
    return SINGLE;
  }
}
