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

  /**
   * Returns the human-readable display label for this door type.
   *
   * <p>Directly returns the immutable {@code label} field configured on the enum constant for UI
   * rendering, opening summaries, and AI prompt generation.
   *
   * @return door type display label
   */
  public String label() {
    return label;
  }

  /**
   * Returns the required structural rough opening width in millimetres.
   *
   * <p>Directly returns {@code roughWidthMm}, including any frame clearance allowance for pre-hung
   * uPVC or French door units.
   *
   * @return rough opening width in millimetres
   */
  public int roughWidthMm() {
    return roughWidthMm;
  }

  /**
   * Returns the required structural rough opening height in millimetres.
   *
   * <p>Directly returns {@code roughHeightMm} configured for this door style.
   *
   * @return rough opening height in millimetres
   */
  public int roughHeightMm() {
    return roughHeightMm;
  }

  /**
   * Returns the minimum wall length in metres required to accommodate this door type.
   *
   * <p>Directly returns {@code minWallMeters}, used by layout and validation checks to ensure
   * adequate framing and corner stud clearance.
   *
   * @return minimum compatible wall length in metres
   */
  public double minWallMeters() {
    return minWallMeters;
  }

  /**
   * Returns the BOM material catalog key for additional door hardware or pre-hung unit items.
   *
   * <p>Directly returns {@code hardwareMaterialKey}, which is {@code null} for standard single
   * timber doors whose basic hardware is covered by general fixings.
   *
   * @return material catalog key, or {@code null} if no extra hardware item is required
   */
  public String hardwareMaterialKey() {
    return hardwareMaterialKey;
  }

  /**
   * Indicates whether this door type adds a dedicated hardware or pre-hung unit line item to the
   * bill of materials.
   *
   * <p>Checks whether {@code hardwareMaterialKey} is non-null.
   *
   * @return {@code true} if {@link #hardwareMaterialKey()} is non-null
   */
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

  /**
   * Returns the number of moving door leaves/panels in this door assembly.
   *
   * <p>Returns 4 for {@link #BIFOLD_3000}, 3 for {@link #BIFOLD_2400}, 2 for {@link #DOUBLE} or
   * French door variants ({@code frenchDoor == true}), and 1 for all single-leaf doors.
   *
   * @return panel/leaf count (1, 2, 3, or 4)
   */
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

  /**
   * Checks whether a wall of the given length can structurally fit this door opening.
   *
   * <p>Compares {@code wallM} against {@code minWallMeters} using {@code wallM >= minWallMeters}.
   *
   * @param wallM wall length in metres
   * @return {@code true} if the wall meets or exceeds the minimum required length
   */
  public boolean fitsWallMeters(double wallM) {
    return wallM >= minWallMeters;
  }

  /**
   * Parses a raw user or parameter string into a {@link ShedDoorType} constant.
   *
   * <p>Returns {@link #SINGLE} when {@code raw} is {@code null} or blank. Otherwise normalizes text
   * via {@code UkPlanningInputs.normalizeAsciiLower} and checks in order: bi-fold keywords via
   * {@code isBiFoldKeyword} (selecting {@link #BIFOLD_3000} or {@link #BIFOLD_2400}), French door
   * keywords (selecting {@link #FRENCH_UPVC} when uPVC/PVC is mentioned or {@link #FRENCH_TIMBER}),
   * remaining uPVC/PVC mentions ({@link #FRENCH_UPVC} if double, else {@link #UPVC_SINGLE}), and
   * finally timber door fallback via {@code parseTimberDoor}.
   *
   * @param raw raw door type string from input parameters
   * @return matched {@link ShedDoorType}, defaulting to {@link #SINGLE}
   */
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

  /**
   * Checks whether normalized input text refers to a bi-fold or full-opening door system.
   *
   * <p>Matches substrings {@code "bi-fold"}, {@code "bifold"}, or {@code "full opening"}.
   *
   * @param lower lower-cased normalized door input
   * @return {@code true} if the text describes a bi-fold door
   */
  private static boolean isBiFoldKeyword(String lower) {
    return lower.contains("bi-fold") || lower.contains("bifold") || lower.contains("full opening");
  }

  /**
   * Checks whether normalized bi-fold input specifies the wider 3.0m 4-panel variant.
   *
   * <p>Matches substrings {@code "3.0"}, {@code "3000"}, or {@code "4-panel"}.
   *
   * @param lower lower-cased normalized door input
   * @return {@code true} if the wide 3.0m bi-fold variant is indicated
   */
  private static boolean isWideBiFoldKeyword(String lower) {
    return lower.contains("3.0") || lower.contains("3000") || lower.contains("4-panel");
  }

  /**
   * Resolves a normalized non-uPVC, non-bi-fold, non-French input to a timber door variant.
   *
   * <p>Returns {@link #DOUBLE} if {@code lower} contains {@code "double"}, {@link #STABLE} if it
   * contains {@code "stable"}, and {@link #SINGLE} otherwise.
   *
   * @param lower lower-cased normalized door input
   * @return resolved timber {@link ShedDoorType}
   */
  private static ShedDoorType parseTimberDoor(String lower) {
    if (lower.contains("double")) {
      return DOUBLE;
    }
    return lower.contains("stable") ? STABLE : SINGLE;
  }
}
