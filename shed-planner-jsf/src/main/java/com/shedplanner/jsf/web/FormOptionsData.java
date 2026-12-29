package com.shedplanner.jsf.web;

import java.util.List;

/** Immutable representation of {@code lookups/shed-form-options.yml}. */
record FormOptionsData(
    List<ShedOptionInfo> baseMaterials,
    List<ShedOptionInfo> roofTypes,
    List<String> flatRoofFallDirections,
    List<String> frontWalls,
    List<String> doorPlacements,
    List<String> doorTypes,
    List<String> includeWindows,
    List<String> windowCounts,
    List<String> windowTypes,
    List<String> windowPlacements,
    List<String> claddings,
    List<String> claddingOrientations,
    List<String> roofingMaterials,
    List<String> insulationScopes,
    List<String> insulationThicknesses,
    List<String> internalLinings,
    List<String> exteriorFinishes,
    List<FinishColourOption> finishColours,
    List<String> studSpacings,
    List<String> floorDeckings,
    List<String> floorSupportStrategies) {

  private static final List<String> DEFAULT_DOOR_TYPES =
      List.of(
          "Single Door",
          "Double Doors",
          "Stable Door",
          "uPVC Single Door",
          "Double French Doors (Timber)",
          "uPVC Double French Doors",
          "uPVC Bi-Fold Doors (2.4m Full Opening)",
          "uPVC Bi-Fold Doors (3.0m Wide Full Opening)");
  private static final List<String> DEFAULT_WINDOW_COUNTS = List.of("0", "1", "2", "3", "4");
  private static final List<String> DEFAULT_WINDOW_TYPES =
      List.of("Fixed", "Opening", "Styrene Panel", "uPVC Fixed", "uPVC Opening");
  private static final List<String> DEFAULT_CLADDING_ORIENTATIONS =
      List.of("Horizontal", "Vertical");
  private static final List<String> DEFAULT_INSULATION_SCOPES =
      List.of("None", "Walls", "Walls & Roof", "Walls, Roof & Floor");
  private static final List<String> DEFAULT_INSULATION_THICKNESSES =
      List.of("25mm", "50mm", "75mm", "100mm");
  private static final List<String> DEFAULT_INTERNAL_LININGS =
      List.of("None", "11mm OSB", "12mm Plywood", "18mm T&G OSB");
  private static final List<String> DEFAULT_EXTERIOR_FINISHES =
      List.of("Clear Preservative", "Wood Stain", "Shed Paint");
  private static final List<FinishColourOption> DEFAULT_FINISH_COLOURS =
      List.of(
          new FinishColourOption("Natural", "#d6ab7c", true),
          new FinishColourOption("Forest Green", "#2f4f3e", false),
          new FinishColourOption("Sage", "#7d947b", false),
          new FinishColourOption("Duck Egg", "#8fb3b8", true),
          new FinishColourOption("Cream", "#ece3ce", true),
          new FinishColourOption("Slate Grey", "#5e6d7a", false),
          new FinishColourOption("Charcoal", "#363b42", false),
          new FinishColourOption("Rustic Brown", "#6e4730", false));

  FormOptionsData {
    baseMaterials = immutable(baseMaterials);
    roofTypes = immutable(roofTypes);
    flatRoofFallDirections = immutable(flatRoofFallDirections);
    frontWalls = immutable(frontWalls);
    doorPlacements = immutable(doorPlacements);
    doorTypes = immutableOrDefault(doorTypes, DEFAULT_DOOR_TYPES);
    includeWindows = immutable(includeWindows);
    windowCounts = immutableOrDefault(windowCounts, DEFAULT_WINDOW_COUNTS);
    windowTypes = immutableOrDefault(windowTypes, DEFAULT_WINDOW_TYPES);
    windowPlacements = immutable(windowPlacements);
    claddings = immutable(claddings);
    claddingOrientations = immutableOrDefault(claddingOrientations, DEFAULT_CLADDING_ORIENTATIONS);
    roofingMaterials = immutable(roofingMaterials);
    insulationScopes = immutableOrDefault(insulationScopes, DEFAULT_INSULATION_SCOPES);
    insulationThicknesses =
        immutableOrDefault(insulationThicknesses, DEFAULT_INSULATION_THICKNESSES);
    internalLinings = immutableOrDefault(internalLinings, DEFAULT_INTERNAL_LININGS);
    exteriorFinishes = immutableOrDefault(exteriorFinishes, DEFAULT_EXTERIOR_FINISHES);
    finishColours = immutableOrDefault(finishColours, DEFAULT_FINISH_COLOURS);
    studSpacings = immutable(studSpacings);
    floorDeckings = immutable(floorDeckings);
    floorSupportStrategies = immutable(floorSupportStrategies);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  FormOptionsData(
      List<ShedOptionInfo> baseMaterials,
      List<ShedOptionInfo> roofTypes,
      List<String> flatRoofFallDirections,
      List<String> frontWalls,
      List<String> doorPlacements,
      List<String> doorTypes,
      List<String> includeWindows,
      List<String> windowCounts,
      List<String> windowTypes,
      List<String> windowPlacements,
      List<String> claddings,
      List<String> roofingMaterials,
      List<String> insulationScopes,
      List<String> insulationThicknesses,
      List<String> internalLinings,
      List<String> exteriorFinishes,
      List<FinishColourOption> finishColours,
      List<String> studSpacings,
      List<String> floorDeckings,
      List<String> floorSupportStrategies) {
    this(
        baseMaterials,
        roofTypes,
        flatRoofFallDirections,
        frontWalls,
        doorPlacements,
        doorTypes,
        includeWindows,
        windowCounts,
        windowTypes,
        windowPlacements,
        claddings,
        DEFAULT_CLADDING_ORIENTATIONS,
        roofingMaterials,
        insulationScopes,
        insulationThicknesses,
        internalLinings,
        exteriorFinishes,
        finishColours,
        studSpacings,
        floorDeckings,
        floorSupportStrategies);
  }

  @SuppressWarnings("PMD.ExcessiveParameterList")
  FormOptionsData(
      List<ShedOptionInfo> baseMaterials,
      List<ShedOptionInfo> roofTypes,
      List<String> flatRoofFallDirections,
      List<String> frontWalls,
      List<String> doorPlacements,
      List<String> includeWindows,
      List<String> windowPlacements,
      List<String> claddings,
      List<String> roofingMaterials,
      List<String> studSpacings,
      List<String> floorDeckings,
      List<String> floorSupportStrategies) {
    this(
        baseMaterials,
        roofTypes,
        flatRoofFallDirections,
        frontWalls,
        doorPlacements,
        DEFAULT_DOOR_TYPES,
        includeWindows,
        DEFAULT_WINDOW_COUNTS,
        DEFAULT_WINDOW_TYPES,
        windowPlacements,
        claddings,
        DEFAULT_CLADDING_ORIENTATIONS,
        roofingMaterials,
        DEFAULT_INSULATION_SCOPES,
        DEFAULT_INSULATION_THICKNESSES,
        DEFAULT_INTERNAL_LININGS,
        DEFAULT_EXTERIOR_FINISHES,
        DEFAULT_FINISH_COLOURS,
        studSpacings,
        floorDeckings,
        floorSupportStrategies);
  }

  /**
   * Returns an unmodifiable copy of the given list, substituting an empty list when {@code null}.
   *
   * <p>Used by the {@link FormOptionsData} compact constructor to guarantee non-null, immutable
   * option lists loaded from YAML configuration.
   *
   * <p>Implementation: returns {@link List#of()} if {@code items} is {@code null}, or {@link
   * List#copyOf(java.util.Collection)} otherwise.
   *
   * @param <T> element type of the option list
   * @param items source list parsed from configuration (may be {@code null})
   * @return unmodifiable non-null list containing the elements of {@code items}, or empty list
   */
  private static <T> List<T> immutable(List<T> items) {
    return items == null ? List.of() : List.copyOf(items);
  }

  /**
   * Returns an unmodifiable copy of {@code items}, or {@code fallback} when {@code items} is {@code
   * null} or empty.
   *
   * <p>Used by the {@link FormOptionsData} compact constructor so optional YAML sections gracefully
   * fall back to built-in default option lists.
   *
   * <p>Implementation: checks {@code items == null || items.isEmpty()}, returning {@code fallback}
   * directly in that case or {@link List#copyOf(java.util.Collection)} otherwise.
   *
   * @param <T> element type of the option list
   * @param items source list parsed from configuration (may be {@code null} or empty)
   * @param fallback default immutable list used when {@code items} provides no entries
   * @return unmodifiable non-empty list from {@code items}, or {@code fallback}
   */
  private static <T> List<T> immutableOrDefault(List<T> items, List<T> fallback) {
    return items == null || items.isEmpty() ? fallback : List.copyOf(items);
  }
}
