package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.ProjectParameterDto;
import java.util.List;

/** Starter use-case presets and quick size chips for the shed design wizard. */
final class ShedWizardPresets {

  private static final double SIZE_MATCH_TOLERANCE_M = 0.02;
  private static final String KEY_WIDTH = "width";
  private static final String KEY_LENGTH = "length";
  private static final String KEY_HEIGHT = "height";
  private static final String KEY_ROOF_TYPE = "roof_type";
  private static final String KEY_BASE_MATERIAL = "base_material";
  private static final String KEY_CLADDING = "cladding";
  private static final String KEY_ROOFING_MATERIAL = "roofing_material";
  private static final String KEY_DOOR_PLACEMENT = "door_placement";
  private static final String KEY_INCLUDE_WINDOWS = "include_windows";
  private static final String DEFAULT_DOOR = "Front Center";
  private static final String UNIT_M = "m";
  private static final String DIM_152 = "1.52";
  private static final String DIM_183 = "1.83";
  private static final String DIM_213 = "2.13";
  private static final String DIM_244 = "2.44";
  private static final String DIM_305 = "3.05";
  private static final String DIM_366 = "3.66";
  private static final String DIM_427 = "4.27";

  private static final List<UseCasePreset> USE_CASE_PRESETS =
      List.of(
          new UseCasePreset(
              "garden_storage",
              "Garden Storage",
              "8×6 ft Apex · Paving Slabs",
              List.of(
                  param(KEY_WIDTH, DIM_183, UNIT_M),
                  param(KEY_LENGTH, DIM_244, UNIT_M),
                  param(KEY_HEIGHT, "2.1", UNIT_M),
                  param(KEY_ROOF_TYPE, "Apex Roof"),
                  param(KEY_BASE_MATERIAL, "Paving Slabs"),
                  param(KEY_CLADDING, "Tongue and Groove"),
                  param(KEY_ROOFING_MATERIAL, "Felt"),
                  param(KEY_DOOR_PLACEMENT, DEFAULT_DOOR),
                  param(KEY_INCLUDE_WINDOWS, "No"))),
          new UseCasePreset(
              "workshop",
              "Workshop",
              "12×8 ft Apex · Concrete Base",
              List.of(
                  param(KEY_WIDTH, DIM_244, UNIT_M),
                  param(KEY_LENGTH, DIM_366, UNIT_M),
                  param(KEY_HEIGHT, "2.3", UNIT_M),
                  param(KEY_ROOF_TYPE, "Apex Roof"),
                  param(KEY_BASE_MATERIAL, "Poured Concrete"),
                  param(KEY_CLADDING, "Tongue and Groove"),
                  param(KEY_ROOFING_MATERIAL, "EPDM"),
                  param(KEY_DOOR_PLACEMENT, DEFAULT_DOOR),
                  param(KEY_INCLUDE_WINDOWS, "Yes"),
                  param("window_placement", "Both Sides"),
                  param("floor_decking", "22mm Flooring Boards"))),
          new UseCasePreset(
              "bike_shed",
              "Bike Shed",
              "7×5 ft Pent · Plastic Grids",
              List.of(
                  param(KEY_WIDTH, DIM_152, UNIT_M),
                  param(KEY_LENGTH, DIM_213, UNIT_M),
                  param(KEY_HEIGHT, "2.0", UNIT_M),
                  param(KEY_ROOF_TYPE, "Pent Roof"),
                  param(KEY_BASE_MATERIAL, "Plastic Grids"),
                  param(KEY_CLADDING, "Feather Board"),
                  param(KEY_ROOFING_MATERIAL, "Felt"),
                  param("front_wall", "Length"),
                  param(KEY_DOOR_PLACEMENT, DEFAULT_DOOR),
                  param(KEY_INCLUDE_WINDOWS, "No"))),
          new UseCasePreset(
              "garden_office",
              "Garden Office",
              "14×10 ft Flat · Ground Screws",
              List.of(
                  param(KEY_WIDTH, DIM_305, UNIT_M),
                  param(KEY_LENGTH, DIM_427, UNIT_M),
                  param(KEY_HEIGHT, "2.2", UNIT_M),
                  param(KEY_ROOF_TYPE, "Flat Roof"),
                  param("flat_roof_fall_direction", "Width"),
                  param(KEY_BASE_MATERIAL, "Ground Screws"),
                  param(KEY_CLADDING, "Log"),
                  param(KEY_ROOFING_MATERIAL, "EPDM"),
                  param("front_wall", "Length"),
                  param(KEY_DOOR_PLACEMENT, DEFAULT_DOOR),
                  param(KEY_INCLUDE_WINDOWS, "Yes"),
                  param("window_placement", "Front & Left Side"),
                  param("floor_decking", "22mm Flooring Boards"))));

  private static final List<QuickSizePreset> QUICK_SIZE_PRESETS =
      List.of(
          new QuickSizePreset("6×4 ft", "1.2 × 1.8m", "1.22", DIM_183),
          new QuickSizePreset("7×5 ft", "1.5 × 2.1m", DIM_152, DIM_213),
          new QuickSizePreset("8×6 ft", "1.8 × 2.4m", DIM_183, DIM_244),
          new QuickSizePreset("10×6 ft", "1.8 × 3.1m", DIM_183, DIM_305),
          new QuickSizePreset("10×8 ft", "2.4 × 3.1m", DIM_244, DIM_305),
          new QuickSizePreset("12×8 ft", "2.4 × 3.7m", DIM_244, DIM_366),
          new QuickSizePreset("14×10 ft", "3.1 × 4.3m", DIM_305, DIM_427));

  private ShedWizardPresets() {}

  static List<UseCasePreset> useCasePresets() {
    return USE_CASE_PRESETS;
  }

  static List<QuickSizePreset> quickSizePresets() {
    return QUICK_SIZE_PRESETS;
  }

  static UseCasePreset findUseCasePreset(String id) {
    if (id == null || id.isBlank()) {
      return null;
    }
    String target = id.trim();
    return USE_CASE_PRESETS.stream()
        .filter(preset -> preset.id().equals(target))
        .findFirst()
        .orElse(null);
  }

  static boolean matchesSize(QuickSizePreset preset, String widthMeters, String lengthMeters) {
    if (preset == null) {
      return false;
    }
    double currentW =
        ShedFormOptions.parseDimension(
            widthMeters,
            DimensionUnitConverter.DEFAULT_WIDTH_M,
            DimensionUnitConverter.MIN_DIMENSION_M,
            DimensionUnitConverter.MAX_WIDTH_M);
    double currentL =
        ShedFormOptions.parseDimension(
            lengthMeters,
            DimensionUnitConverter.DEFAULT_LENGTH_M,
            DimensionUnitConverter.MIN_DIMENSION_M,
            DimensionUnitConverter.MAX_LENGTH_M);
    double targetW = Double.parseDouble(preset.widthMeters());
    double targetL = Double.parseDouble(preset.lengthMeters());
    return Math.abs(currentW - targetW) <= SIZE_MATCH_TOLERANCE_M
        && Math.abs(currentL - targetL) <= SIZE_MATCH_TOLERANCE_M;
  }

  private static ProjectParameterDto param(String key, String value) {
    return new ProjectParameterDto(key, value, "");
  }

  private static ProjectParameterDto param(String key, String value, String unit) {
    return new ProjectParameterDto(key, value, unit);
  }

  public record UseCasePreset(
      String id, String title, String subtitle, List<ProjectParameterDto> parameters) {
    public UseCasePreset {
      parameters = parameters == null ? List.of() : List.copyOf(parameters);
    }
  }

  public record QuickSizePreset(
      String label, String metricHint, String widthMeters, String lengthMeters) {}
}
