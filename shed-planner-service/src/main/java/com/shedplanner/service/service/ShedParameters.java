package com.shedplanner.service.service;

import com.shedplanner.service.domain.ProjectParameter;
import com.shedplanner.service.domain.ShedProject;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Normalized shed project parameters used by the engineering calculator and diagram builder. */
public record ShedParameters(
    double widthMeters,
    double lengthMeters,
    double heightMeters,
    String baseMaterial,
    String roofType,
    String cladding,
    String roofingMaterial,
    int studSpacingMm,
    String floorDecking,
    String floorSupportStrategy) {

  public static final double DEFAULT_WIDTH_M = 2.4;
  public static final double DEFAULT_LENGTH_M = 3.0;
  public static final double DEFAULT_HEIGHT_M = 2.2;
  public static final String DEFAULT_BASE_MATERIAL = "Paving Slabs";
  public static final String DEFAULT_ROOF_TYPE = "Apex Roof";
  public static final String DEFAULT_CLADDING = "Tongue and Groove";
  public static final String DEFAULT_ROOFING_MATERIAL = "Felt";
  public static final int DEFAULT_STUD_SPACING_MM = 400;
  public static final int WIDE_STUD_SPACING_MM = 600;
  public static final String DEFAULT_FLOOR_DECKING = "18mm OSB";
  public static final String DEFAULT_FLOOR_SUPPORT_STRATEGY = "Deeper Timber Joists";

  private static final double MIN_DIMENSION_M = 1.0;
  private static final double MAX_WIDTH_M = 12.0;
  private static final double MAX_LENGTH_M = 20.0;
  private static final double MIN_HEIGHT_M = 1.8;
  private static final double MAX_HEIGHT_M = 4.0;
  private static final double METER_THRESHOLD = 1.0;
  private static final int SPACING_CUTOFF_MM = 500;

  public static ShedParameters fromProject(ShedProject project) {
    Map<String, String> values = new HashMap<>();
    for (ProjectParameter parameter : project.getParameters()) {
      String key = parameter.getParamKey().trim().toLowerCase(Locale.ROOT);
      String value = parameter.getParamValue() == null ? "" : parameter.getParamValue().trim();
      values.put(key, value);
    }

    return new ShedParameters(
        parseDimension(values.get("width"), DEFAULT_WIDTH_M, MIN_DIMENSION_M, MAX_WIDTH_M),
        parseDimension(values.get("length"), DEFAULT_LENGTH_M, MIN_DIMENSION_M, MAX_LENGTH_M),
        parseDimension(values.get("height"), DEFAULT_HEIGHT_M, MIN_HEIGHT_M, MAX_HEIGHT_M),
        textOrDefault(values.get("base_material"), DEFAULT_BASE_MATERIAL),
        textOrDefault(values.get("roof_type"), DEFAULT_ROOF_TYPE),
        textOrDefault(values.get("cladding"), DEFAULT_CLADDING),
        textOrDefault(values.get("roofing_material"), DEFAULT_ROOFING_MATERIAL),
        parseSpacingMm(values.get("stud_spacing")),
        textOrDefault(values.get("floor_decking"), DEFAULT_FLOOR_DECKING),
        textOrDefault(values.get("floor_support_strategy"), DEFAULT_FLOOR_SUPPORT_STRATEGY));
  }

  public boolean isSolidBase() {
    String lower = baseMaterial.toLowerCase(Locale.ROOT);
    return lower.contains("concrete")
        || lower.contains("paving")
        || lower.contains("slab")
        || lower.contains("grid")
        || lower.contains("gravel");
  }

  public boolean usesGroundScrews() {
    return !isSolidBase() && baseMaterial.toLowerCase(Locale.ROOT).contains("screw");
  }

  public boolean usesFlooringBoards22mm() {
    String lower = floorDecking.toLowerCase(Locale.ROOT);
    return lower.contains("22") || lower.contains("board");
  }

  public boolean prefersMoreGroundSupports() {
    String lower = floorSupportStrategy.toLowerCase(Locale.ROOT);
    return lower.contains("support") || lower.contains("screw") || lower.contains("pillar");
  }

  private static double parseDimension(String raw, double defaultValue, double min, double max) {
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    try {
      double parsed = Double.parseDouble(raw);
      if (!Double.isFinite(parsed) || parsed <= 0) {
        return defaultValue;
      }
      return Math.max(min, Math.min(max, parsed));
    } catch (NumberFormatException ex) {
      return defaultValue;
    }
  }

  private static int parseSpacingMm(String raw) {
    if (raw == null || raw.isBlank()) {
      return DEFAULT_STUD_SPACING_MM;
    }
    try {
      double parsed = Double.parseDouble(raw);
      if (!Double.isFinite(parsed) || parsed <= 0) {
        return DEFAULT_STUD_SPACING_MM;
      }
      double mm = parsed <= METER_THRESHOLD ? parsed * 1000.0 : parsed;
      return mm >= SPACING_CUTOFF_MM ? WIDE_STUD_SPACING_MM : DEFAULT_STUD_SPACING_MM;
    } catch (NumberFormatException ex) {
      return DEFAULT_STUD_SPACING_MM;
    }
  }

  private static String textOrDefault(String raw, String defaultValue) {
    return raw == null || raw.isBlank() ? defaultValue : raw;
  }
}
