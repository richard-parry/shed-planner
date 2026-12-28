package com.shedplanner.planner.service;

/** Grouped configuration for cladding orientation and optional roof trim / guttering options. */
public record ShedEnvelopeSpec(
    String claddingOrientation, boolean includeRoofTrim, boolean includeGuttering) {

  public static final String KEY_CLADDING_ORIENTATION = "cladding_orientation";
  public static final String KEY_INCLUDE_ROOF_TRIM = "include_roof_trim";
  public static final String KEY_INCLUDE_GUTTERING = "include_guttering";

  public static final String ORIENTATION_HORIZONTAL = "Horizontal";
  public static final String ORIENTATION_VERTICAL = "Vertical";

  public static final ShedEnvelopeSpec DEFAULT =
      new ShedEnvelopeSpec(ORIENTATION_HORIZONTAL, false, false);

  public ShedEnvelopeSpec {
    claddingOrientation = normalizeOrientation(claddingOrientation);
  }

  public static ShedEnvelopeSpec fromValues(
      String orientationRaw, String roofTrimRaw, String gutteringRaw) {
    return new ShedEnvelopeSpec(
        orientationRaw, parseBoolean(roofTrimRaw), parseBoolean(gutteringRaw));
  }

  public boolean isVertical() {
    return ORIENTATION_VERTICAL.equals(claddingOrientation);
  }

  private static String normalizeOrientation(String raw) {
    if (raw == null || raw.isBlank()) {
      return ORIENTATION_HORIZONTAL;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return lower.contains("vert") ? ORIENTATION_VERTICAL : ORIENTATION_HORIZONTAL;
  }

  private static boolean parseBoolean(String raw) {
    if (raw == null || raw.isBlank()) {
      return false;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return "true".equals(lower) || "yes".equals(lower) || "1".equals(lower);
  }
}
