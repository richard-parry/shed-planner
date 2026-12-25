package com.shedplanner.jsf.web;

import java.util.List;

/** Immutable representation of {@code lookups/shed-form-options.yml}. */
record FormOptionsData(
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

  FormOptionsData {
    baseMaterials = immutable(baseMaterials);
    roofTypes = immutable(roofTypes);
    flatRoofFallDirections = immutable(flatRoofFallDirections);
    frontWalls = immutable(frontWalls);
    doorPlacements = immutable(doorPlacements);
    includeWindows = immutable(includeWindows);
    windowPlacements = immutable(windowPlacements);
    claddings = immutable(claddings);
    roofingMaterials = immutable(roofingMaterials);
    studSpacings = immutable(studSpacings);
    floorDeckings = immutable(floorDeckings);
    floorSupportStrategies = immutable(floorSupportStrategies);
  }

  private static <T> List<T> immutable(List<T> items) {
    return items == null ? List.of() : List.copyOf(items);
  }
}
