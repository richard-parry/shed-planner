package com.shedplanner.planner.service;

/** Supported shed window glazing and frame types. */
public enum ShedWindowType {
  FIXED("Fixed", "shed_window_600", "glazed timber-framed shed windows"),
  OPENING(
      "Opening",
      "shed_window_opening_600",
      "opening casement glazed timber shed windows with latches"),
  STYRENE_PANEL(
      "Styrene Panel",
      "shed_window_styrene_600",
      "clear shatterproof styrene-panel timber shed windows");

  private final String label;
  private final String materialKey;
  private final String promptPhrase;

  ShedWindowType(String label, String materialKey, String promptPhrase) {
    this.label = label;
    this.materialKey = materialKey;
    this.promptPhrase = promptPhrase;
  }

  public String label() {
    return label;
  }

  public String materialKey() {
    return materialKey;
  }

  public String promptPhrase() {
    return promptPhrase;
  }

  public static ShedWindowType parse(String raw) {
    if (raw == null || raw.isBlank()) {
      return FIXED;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    if (lower.contains("opening") || lower.contains("casement")) {
      return OPENING;
    }
    if (lower.contains("styrene")) {
      return STYRENE_PANEL;
    }
    return FIXED;
  }
}
