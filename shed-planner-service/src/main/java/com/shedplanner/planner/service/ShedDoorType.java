package com.shedplanner.planner.service;

/** Supported shed door styles with rough opening dimensions and optional material/hardware keys. */
public enum ShedDoorType {
  SINGLE("Single Door", 850, 1900, 1.0, null, false, false, false, false, false),
  DOUBLE("Double Doors", 1500, 1900, 2.1, "door_hardware_double", true, false, false, false, false),
  STABLE("Stable Door", 850, 1900, 1.0, "door_hardware_stable", false, false, false, false, false),
  UPVC_SINGLE(
      "uPVC Single Door", 920, 1950, 1.4, "upvc_door_single", false, true, true, false, false),
  FRENCH_TIMBER(
      "Double French Doors (Timber)",
      1500,
      1950,
      2.1,
      "french_doors_timber",
      true,
      false,
      true,
      true,
      false),
  FRENCH_UPVC(
      "uPVC Double French Doors",
      1520,
      1950,
      2.1,
      "upvc_french_doors",
      true,
      true,
      true,
      true,
      false),
  BIFOLD_2400(
      "uPVC Bi-Fold Doors (2.4m Full Opening)",
      2420,
      1950,
      2.9,
      "upvc_bifold_doors_2400",
      true,
      true,
      true,
      false,
      true),
  BIFOLD_3000(
      "uPVC Bi-Fold Doors (3.0m Wide Full Opening)",
      3020,
      1950,
      3.5,
      "upvc_bifold_doors_3000",
      true,
      true,
      true,
      false,
      true);

  private final String label;
  private final int roughWidthMm;
  private final int roughHeightMm;
  private final double minWallMeters;
  private final String hardwareMaterialKey;
  private final boolean wideOpening;
  private final boolean upvc;
  private final boolean preHungUnit;
  private final boolean frenchDoor;
  private final boolean fullOpeningBiFold;

  @SuppressWarnings("PMD.ExcessiveParameterList")
  ShedDoorType(
      String label,
      int roughWidthMm,
      int roughHeightMm,
      double minWallMeters,
      String hardwareMaterialKey,
      boolean wideOpening,
      boolean upvc,
      boolean preHungUnit,
      boolean frenchDoor,
      boolean fullOpeningBiFold) {
    this.label = label;
    this.roughWidthMm = roughWidthMm;
    this.roughHeightMm = roughHeightMm;
    this.minWallMeters = minWallMeters;
    this.hardwareMaterialKey = hardwareMaterialKey;
    this.wideOpening = wideOpening;
    this.upvc = upvc;
    this.preHungUnit = preHungUnit;
    this.frenchDoor = frenchDoor;
    this.fullOpeningBiFold = fullOpeningBiFold;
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

  public double minWallMeters() {
    return minWallMeters;
  }

  public String hardwareMaterialKey() {
    return hardwareMaterialKey;
  }

  public boolean hasExtraHardware() {
    return hardwareMaterialKey != null;
  }

  public boolean isWideOpening() {
    return wideOpening;
  }

  public boolean isUpvc() {
    return upvc;
  }

  public boolean isPreHungUnit() {
    return preHungUnit;
  }

  public boolean isFrenchDoor() {
    return frenchDoor;
  }

  public boolean isFullOpeningBiFold() {
    return fullOpeningBiFold;
  }

  public boolean isGlazed() {
    return preHungUnit;
  }

  public int panelCount() {
    if (this == BIFOLD_3000) {
      return 4;
    }
    if (this == BIFOLD_2400) {
      return 3;
    }
    if (this == DOUBLE || frenchDoor) {
      return 2;
    }
    return 1;
  }

  public boolean fitsWallMeters(double wallM) {
    return wallM >= minWallMeters;
  }

  public static ShedDoorType parse(String raw) {
    if (raw == null || raw.isBlank()) {
      return SINGLE;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (isBiFoldKeyword(lower)) {
      return isWideBiFoldKeyword(lower) ? BIFOLD_3000 : BIFOLD_2400;
    }
    boolean mentionsUpvc = lower.contains("upvc") || lower.contains("pvc");
    if (lower.contains("french")) {
      return mentionsUpvc ? FRENCH_UPVC : FRENCH_TIMBER;
    }
    if (mentionsUpvc) {
      return lower.contains("double") ? FRENCH_UPVC : UPVC_SINGLE;
    }
    return parseTimberDoor(lower);
  }

  private static boolean isBiFoldKeyword(String lower) {
    return lower.contains("bi-fold") || lower.contains("bifold") || lower.contains("full opening");
  }

  private static boolean isWideBiFoldKeyword(String lower) {
    return lower.contains("3.0") || lower.contains("3000") || lower.contains("4-panel");
  }

  private static ShedDoorType parseTimberDoor(String lower) {
    if (lower.contains("double")) {
      return DOUBLE;
    }
    return lower.contains("stable") ? STABLE : SINGLE;
  }
}
