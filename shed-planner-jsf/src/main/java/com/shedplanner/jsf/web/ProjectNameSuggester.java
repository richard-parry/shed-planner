package com.shedplanner.jsf.web;

/** Generates sensible default project names and descriptions while users explore the wizard. */
final class ProjectNameSuggester {

  private ProjectNameSuggester() {}

  static String suggestName(String roofType, String widthMeters, String lengthMeters) {
    String style = shortRoofLabel(roofType);
    String w = normalizeDim(widthMeters, DimensionUnitConverter.DEFAULT_WIDTH_M);
    String l = normalizeDim(lengthMeters, DimensionUnitConverter.DEFAULT_LENGTH_M);
    return style + " Shed " + w + " × " + l + "m";
  }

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
