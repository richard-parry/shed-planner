package com.shedplanner.planner.service;

/** Supported shed window glazing and frame types. */
public enum ShedWindowType {
  FIXED("Fixed", "shed_window_600", "glazed timber-framed shed windows", false),
  OPENING(
      "Opening",
      "shed_window_opening_600",
      "opening casement glazed timber shed windows with latches",
      false),
  STYRENE_PANEL(
      "Styrene Panel",
      "shed_window_styrene_600",
      "clear shatterproof styrene-panel timber shed windows",
      false),
  UPVC_FIXED(
      "uPVC Fixed", "shed_window_upvc_fixed", "white uPVC double-glazed fixed shed windows", true),
  UPVC_OPENING(
      "uPVC Opening",
      "shed_window_upvc_opening",
      "white uPVC double-glazed opening casement shed windows with locking handles",
      true);

  private static final int TIMBER_ROUGH_SIZE_MM = 600;
  private static final int UPVC_ROUGH_SIZE_MM = 620;

  private final String label;
  private final String materialKey;
  private final String promptPhrase;
  private final boolean upvc;

  ShedWindowType(String label, String materialKey, String promptPhrase, boolean upvc) {
    this.label = label;
    this.materialKey = materialKey;
    this.promptPhrase = promptPhrase;
    this.upvc = upvc;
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

  public boolean isUpvc() {
    return upvc;
  }

  public int roughOpeningSizeMm() {
    return upvc ? UPVC_ROUGH_SIZE_MM : TIMBER_ROUGH_SIZE_MM;
  }

  public static ShedWindowType parse(String raw) {
    if (raw == null || raw.isBlank()) {
      return FIXED;
    }
    String lower = UkPlanningInputs.normalizeAsciiLower(raw);
    boolean mentionsUpvc = lower.contains("upvc") || lower.contains("pvc");
    if (mentionsUpvc) {
      return lower.contains("opening") || lower.contains("casement") ? UPVC_OPENING : UPVC_FIXED;
    }
    if (lower.contains("opening") || lower.contains("casement")) {
      return OPENING;
    }
    if (lower.contains("styrene")) {
      return STYRENE_PANEL;
    }
    return FIXED;
  }
}
