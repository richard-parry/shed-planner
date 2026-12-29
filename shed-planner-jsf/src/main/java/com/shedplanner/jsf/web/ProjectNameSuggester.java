package com.shedplanner.jsf.web;

/** Generates sensible default project names and descriptions while users explore the wizard. */
final class ProjectNameSuggester {

  private ProjectNameSuggester() {}

  /**
   * Suggests a concise default project name from the selected roof style and footprint dimensions.
   * Used to prefill or update the project name while users configure dimensions in the wizard.
   *
   * <p>Maps {@code roofType} to a short style label via {@link #shortRoofLabel(String)}, normalizes
   * {@code widthMeters} and {@code lengthMeters} via {@link #normalizeDim(String, double)} using
   * {@code DimensionUnitConverter} defaults, and formats {@code "<style> Shed <w> × <l>m"}.
   *
   * @param roofType selected roof style name
   * @param widthMeters raw shed width in meters
   * @param lengthMeters raw shed length in meters
   * @return suggested project title
   */
  static String suggestName(String roofType, String widthMeters, String lengthMeters) {
    String style = shortRoofLabel(roofType);
    String w = normalizeDim(widthMeters, DimensionUnitConverter.DEFAULT_WIDTH_M);
    String l = normalizeDim(lengthMeters, DimensionUnitConverter.DEFAULT_LENGTH_M);
    return style + " Shed " + w + " × " + l + "m";
  }

  /**
   * Suggests a default one-line project description summarizing dimensions, roof style, and base
   * material. Used to auto-populate the description field in the project creation wizard.
   *
   * <p>Defaults blank {@code roofType} to {@code "Apex Roof"} and blank {@code baseMaterial} to
   * {@code CreateProjectBean.DEFAULT_BASE_MATERIAL}, normalizes width and length via {@link
   * #normalizeDim(String, double)}, and formats {@code "<w>m × <l>m <roof> shed on <base>"}.
   *
   * @param roofType selected roof style name
   * @param widthMeters raw shed width in meters
   * @param lengthMeters raw shed length in meters
   * @param baseMaterial selected base material name
   * @return suggested project description string
   */
  static String suggestDescription(
      String roofType, String widthMeters, String lengthMeters, String baseMaterial) {
    String roof = roofType == null || roofType.isBlank() ? "Apex Roof" : roofType.trim();
    String base =
        baseMaterial == null || baseMaterial.isBlank()
            ? CreateProjectBean.DEFAULT_BASE_MATERIAL
            : baseMaterial.trim();
    String w = normalizeDim(widthMeters, DimensionUnitConverter.DEFAULT_WIDTH_M);
    String l = normalizeDim(lengthMeters, DimensionUnitConverter.DEFAULT_LENGTH_M);
    return w + "m × " + l + "m " + roof + " shed on " + base;
  }

  /**
   * Maps a full roof type label to a compact name prefix. Used by {@link #suggestName(String,
   * String, String)} to keep suggested titles short and readable.
   *
   * <p>Returns {@code "Apex"} for null or blank input and switches on the trimmed roof type string
   * to map {@code "Pent Roof"}, {@code "Barn (Gambrel)"}, {@code "Lean-To"}, and {@code "Flat
   * Roof"}, defaulting unrecognized values to {@code "Apex"}.
   *
   * @param roofType full roof type label
   * @return short roof label for project naming
   */
  private static String shortRoofLabel(String roofType) {
    if (roofType == null || roofType.isBlank()) {
      return "Apex";
    }
    return switch (roofType.trim()) {
      case "Pent Roof" -> "Pent";
      case "Barn (Gambrel)" -> "Barn";
      case "Lean-To" -> "Lean-To";
      case "Flat Roof" -> "Flat-Roof";
      default -> "Apex";
    };
  }

  /**
   * Parses and canonically formats a dimension string in meters, falling back to a default value
   * when missing or invalid. Used by name and description suggesters to ensure clean numeric
   * formatting even while fields are incomplete.
   *
   * <p>Parses {@code raw} as a double when non-blank; if parsing fails or the value is non-finite
   * or {@code <= 0.0}, formats {@code fallback} instead, delegating formatting to {@code
   * DimensionUnitConverter.formatCanonicalMeters}.
   *
   * @param raw raw dimension string in meters
   * @param fallback positive default dimension in meters used when {@code raw} is invalid
   * @return canonically formatted dimension string
   */
  private static String normalizeDim(String raw, double fallback) {
    if (raw == null || raw.isBlank()) {
      return DimensionUnitConverter.formatCanonicalMeters(fallback);
    }
    try {
      double parsed = Double.parseDouble(raw.trim());
      if (!Double.isFinite(parsed) || parsed <= 0.0) {
        return DimensionUnitConverter.formatCanonicalMeters(fallback);
      }
      return DimensionUnitConverter.formatCanonicalMeters(parsed);
    } catch (NumberFormatException ex) {
      return DimensionUnitConverter.formatCanonicalMeters(fallback);
    }
  }
}
