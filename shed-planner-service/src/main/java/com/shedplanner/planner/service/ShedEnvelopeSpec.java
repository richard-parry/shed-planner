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

  /**
   * Builds a {@link ShedEnvelopeSpec} from raw string parameter values.
   *
   * <p>Passes {@code orientationRaw} directly to the canonical record constructor (which normalizes
   * it via {@code normalizeOrientation}) and parses {@code roofTrimRaw} and {@code gutteringRaw}
   * with {@code parseBoolean}.
   *
   * @param orientationRaw raw cladding orientation parameter value
   * @param roofTrimRaw raw roof trim boolean flag string
   * @param gutteringRaw raw guttering boolean flag string
   * @return normalized {@link ShedEnvelopeSpec} instance
   */
  public static ShedEnvelopeSpec fromValues(
      String orientationRaw, String roofTrimRaw, String gutteringRaw) {
    return new ShedEnvelopeSpec(
        orientationRaw, parseBoolean(roofTrimRaw), parseBoolean(gutteringRaw));
  }

  /**
   * Indicates whether wall cladding boards are installed vertically rather than horizontally.
   *
   * <p>Compares {@code claddingOrientation} against {@link #ORIENTATION_VERTICAL}.
   *
   * @return {@code true} if {@code claddingOrientation} equals {@link #ORIENTATION_VERTICAL}
   */
  public boolean isVertical() {
    return ORIENTATION_VERTICAL.equals(claddingOrientation);
  }

  /**
   * Normalizes a raw cladding orientation string to {@link #ORIENTATION_VERTICAL} or {@link
   * #ORIENTATION_HORIZONTAL}.
   *
   * <p>Returns {@link #ORIENTATION_HORIZONTAL} when {@code raw} is {@code null} or blank; otherwise
   * lower-cases via {@code UkPlanningInputs.normalizeAsciiLower} and checks for the substring
   * {@code "vert"}.
   *
   * @param raw raw cladding orientation string
   * @return canonical orientation label ({@code "Vertical"} or {@code "Horizontal"})
   */
  private static String normalizeOrientation(String raw) {
    if (raw == null || raw.isBlank()) {
      return ORIENTATION_HORIZONTAL;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return lower.contains("vert") ? ORIENTATION_VERTICAL : ORIENTATION_HORIZONTAL;
  }

  /**
   * Parses a lenient boolean parameter string into a primitive {@code boolean}.
   *
   * <p>Returns {@code false} for {@code null} or blank inputs; otherwise normalizes via {@code
   * UkPlanningInputs.normalizeAsciiLower} and returns {@code true} only for {@code "true"}, {@code
   * "yes"}, or {@code "1"}.
   *
   * @param raw raw boolean parameter value
   * @return {@code true} when {@code raw} represents an affirmative flag, otherwise {@code false}
   */
  private static boolean parseBoolean(String raw) {
    if (raw == null || raw.isBlank()) {
      return false;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    return "true".equals(lower) || "yes".equals(lower) || "1".equals(lower);
  }
}
