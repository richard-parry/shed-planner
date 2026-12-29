package com.shedplanner.planner.service;

/** Active AI provider chosen for executing a dual-provider request. */
public enum AiProviderType {
  GEMINI("Gemini"),
  LOCALAI("LocalAI");

  public static final String PREF_AUTO = "AUTO";
  public static final String PREF_LOCALAI = "LOCALAI";
  public static final String PREF_GEMINI = "GEMINI";
  private static final String LOWER_AUTO = "auto";
  private static final String LOWER_LOCALAI = "localai";
  private static final String LOWER_GEMINI = "gemini";

  private final String displayName;

  AiProviderType(String displayName) {
    this.displayName = displayName;
  }

  /**
   * Returns the human-readable provider label used in logs, UI responses, and error messages.
   *
   * <p>Reads the {@link #displayName} field initialized by the enum constant.
   *
   * @return the display name of this AI provider (for example, {@code "Gemini"} or {@code
   *     "LocalAI"})
   */
  public String displayName() {
    return displayName;
  }

  /**
   * Normalizes a persisted or user-supplied AI provider preference into a canonical constant.
   *
   * <p>Used when reading stored settings where missing, blank, or unrecognized values should safely
   * fall back to automatic selection. Converts {@code rawPreference} to trimmed ASCII lowercase via
   * {@link UkPlanningInputs#normalizeAsciiLower(String)} and returns {@link #PREF_LOCALAI} or
   * {@link #PREF_GEMINI} when matched, defaulting to {@link #PREF_AUTO} otherwise.
   *
   * @param rawPreference the raw preference string from storage or user settings, which may be
   *     {@code null}
   * @return the normalized preference constant: {@link #PREF_LOCALAI}, {@link #PREF_GEMINI}, or
   *     {@link #PREF_AUTO}
   */
  static String normalizePreference(String rawPreference) {
    String lower = UkPlanningInputs.normalizeAsciiLower(rawPreference);
    if (LOWER_LOCALAI.equals(lower)) {
      return PREF_LOCALAI;
    }
    if (LOWER_GEMINI.equals(lower)) {
      return PREF_GEMINI;
    }
    return PREF_AUTO;
  }

  /**
   * Validates and canonicalizes an incoming AI provider preference from API or settings updates.
   *
   * <p>Used when saving user preferences so invalid choices fail fast instead of falling back
   * silently. Converts {@code rawPreference} to trimmed ASCII lowercase via {@link
   * UkPlanningInputs#normalizeAsciiLower(String)} and maps it to {@link #PREF_AUTO}, {@link
   * #PREF_LOCALAI}, or {@link #PREF_GEMINI}.
   *
   * @param rawPreference the candidate preference string supplied by the caller
   * @return the canonical uppercase preference string ({@code AUTO}, {@code LOCALAI}, or {@code
   *     GEMINI})
   * @throws IllegalArgumentException if {@code rawPreference} does not match one of the supported
   *     preferences
   */
  static String validatePreference(String rawPreference) {
    String lower = UkPlanningInputs.normalizeAsciiLower(rawPreference);
    if (LOWER_AUTO.equals(lower)) {
      return PREF_AUTO;
    }
    if (LOWER_LOCALAI.equals(lower)) {
      return PREF_LOCALAI;
    }
    if (LOWER_GEMINI.equals(lower)) {
      return PREF_GEMINI;
    }
    throw new IllegalArgumentException("AI provider preference must be AUTO, LOCALAI, or GEMINI.");
  }

  public record ResolvedAiProvider(AiProviderType provider, String geminiApiKey) {
    /**
     * Reports whether the resolved provider targets Google Gemini rather than LocalAI.
     *
     * <p>Used by routers and orchestration services to branch between Gemini API execution (which
     * uses {@code geminiApiKey}) and local inference. Compares {@code provider} by identity against
     * {@link AiProviderType#GEMINI}.
     *
     * @return {@code true} if {@code provider} is {@link AiProviderType#GEMINI}, {@code false}
     *     otherwise
     */
    public boolean isGemini() {
      return provider == GEMINI;
    }
  }
}
