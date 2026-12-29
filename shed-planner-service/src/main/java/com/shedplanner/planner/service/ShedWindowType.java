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

  /**
   * Returns the human-readable UI label for this window type.
   *
   * <p>Used in display summaries, configuration controls, and parameter reporting.
   *
   * <p>Returns the enum constant's configured {@code label} field.
   *
   * @return display label such as {@code "Fixed"} or {@code "uPVC Opening"}
   */
  public String label() {
    return label;
  }

  /**
   * Returns the bill-of-materials catalog key associated with this window type.
   *
   * <p>Used by BOM calculators to look up pricing and SKU entries for windows.
   *
   * <p>Returns the enum constant's configured {@code materialKey} field.
   *
   * @return material catalog key (e.g., {@code "shed_window_600"})
   */
  public String materialKey() {
    return materialKey;
  }

  /**
   * Returns the natural-language phrase describing this window style for visual generation prompts.
   *
   * <p>Used by {@link ShedVisualPromptBuilder} when assembling window descriptions.
   *
   * <p>Returns the enum constant's configured {@code promptPhrase} field.
   *
   * @return descriptive window phrase for image prompts
   */
  public String promptPhrase() {
    return promptPhrase;
  }

  public boolean isUpvc() {
    return upvc;
  }

  /**
   * Returns the square rough-opening width and height in millimeters for framing this window type.
   *
   * <p>Used by wall framing and opening-layout calculations to size header and trimmer spaces.
   *
   * <p>Returns {@link #UPVC_ROUGH_SIZE_MM} (620mm) when {@code upvc} is {@code true}, or {@link
   * #TIMBER_ROUGH_SIZE_MM} (600mm) for timber-framed windows.
   *
   * @return rough opening size in millimeters
   */
  public int roughOpeningSizeMm() {
    return upvc ? UPVC_ROUGH_SIZE_MM : TIMBER_ROUGH_SIZE_MM;
  }

  /**
   * Parses a raw string value into a {@link ShedWindowType}, defaulting to {@link #FIXED}.
   *
   * <p>Used during parameter loading to tolerate varied user or legacy labels.
   *
   * <p>Returns {@link #FIXED} for null or blank inputs; normalizes to ASCII lowercase and checks
   * for {@code "upvc"}/{@code "pvc"} (selecting {@link #UPVC_OPENING} if {@code "opening"} or
   * {@code "casement"} is also present, else {@link #UPVC_FIXED}), then checks for {@code
   * "opening"}/{@code "casement"} ({@link #OPENING}), {@code "styrene"} ({@link #STYRENE_PANEL}),
   * and otherwise falls back to {@link #FIXED}.
   *
   * @param raw raw window type parameter string
   * @return resolved {@link ShedWindowType} enum constant
   */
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
