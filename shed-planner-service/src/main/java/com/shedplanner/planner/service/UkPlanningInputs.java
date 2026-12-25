package com.shedplanner.planner.service;

import com.shedplanner.planner.domain.ProjectParameter;
import com.shedplanner.planner.domain.ShedProject;
import java.util.HashMap;
import java.util.Map;

/** Normalized UK planning permission inputs parsed from a project's persisted parameters. */
record UkPlanningInputs(
    boolean enabled,
    boolean within2mOfBoundary,
    String landDesignation,
    Double gardenAreaM2,
    boolean frontOfHouse,
    boolean raisedPlatform,
    boolean over20mFromHouse) {

  static final String KEY_ENABLED = "uk_planning_check";
  static final String KEY_BOUNDARY = "uk_planning_boundary";
  static final String KEY_LAND_DESIGNATION = "uk_planning_land_designation";
  static final String KEY_GARDEN_AREA = "uk_planning_garden_area";
  static final String KEY_FRONT_OF_HOUSE = "uk_planning_front_of_house";
  static final String KEY_RAISED_PLATFORM = "uk_planning_raised_platform";
  static final String KEY_OVER_20M_FROM_HOUSE = "uk_planning_over_20m_from_house";

  static final String BOUNDARY_WITHIN_2M = "within_2m";
  static final String LAND_NONE = "none";
  static final String LAND_DESIGNATED = "designated_land";
  static final String LAND_LISTED_BUILDING = "listed_building";
  private static final String TRUE_VALUE = "true";
  private static final int ASCII_CASE_OFFSET = 'a' - 'A';

  static UkPlanningInputs fromProject(ShedProject project) {
    Map<String, String> values = new HashMap<>();
    if (project != null) {
      for (ProjectParameter parameter : project.getParameters()) {
        String key = normalizeAsciiLower(parameter.getParamKey());
        String value = parameter.getParamValue() == null ? "" : parameter.getParamValue().trim();
        values.put(key, value);
      }
    }

    return new UkPlanningInputs(
        TRUE_VALUE.equals(normalizeAsciiLower(values.get(KEY_ENABLED))),
        BOUNDARY_WITHIN_2M.equals(normalizeAsciiLower(values.get(KEY_BOUNDARY))),
        normalizeLandDesignation(values.get(KEY_LAND_DESIGNATION)),
        parsePositiveDouble(values.get(KEY_GARDEN_AREA)),
        TRUE_VALUE.equals(normalizeAsciiLower(values.get(KEY_FRONT_OF_HOUSE))),
        TRUE_VALUE.equals(normalizeAsciiLower(values.get(KEY_RAISED_PLATFORM))),
        TRUE_VALUE.equals(normalizeAsciiLower(values.get(KEY_OVER_20M_FROM_HOUSE))));
  }

  private static String normalizeLandDesignation(String raw) {
    if (raw == null || raw.isBlank()) {
      return LAND_NONE;
    }
    String lower = normalizeAsciiLower(raw);
    if (LAND_LISTED_BUILDING.equals(lower)) {
      return LAND_LISTED_BUILDING;
    }
    if (LAND_DESIGNATED.equals(lower)) {
      return LAND_DESIGNATED;
    }
    return LAND_NONE;
  }

  static String normalizeAsciiLower(String raw) {
    if (raw == null) {
      return "";
    }
    String trimmed = raw.trim();
    StringBuilder sb = new StringBuilder(trimmed.length());
    for (int i = 0; i < trimmed.length(); i++) {
      char c = trimmed.charAt(i);
      sb.append(c >= 'A' && c <= 'Z' ? (char) (c + ASCII_CASE_OFFSET) : c);
    }
    return sb.toString();
  }

  private static Double parsePositiveDouble(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    try {
      double parsed = Double.parseDouble(raw);
      return Double.isFinite(parsed) && parsed > 0.0 ? parsed : null;
    } catch (NumberFormatException ex) {
      return null;
    }
  }
}
