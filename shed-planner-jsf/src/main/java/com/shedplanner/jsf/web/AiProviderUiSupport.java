package com.shedplanner.jsf.web;

import com.shedplanner.jsf.dto.GeminiKeyStatusDto;
import java.util.List;
import java.util.Locale;

/** Shared UI availability and provider-label rules for dual-provider AI cards. */
final class AiProviderUiSupport {

  static final String PREF_AUTO = "AUTO";
  static final String PREF_LOCALAI = "LOCALAI";
  static final String PREF_GEMINI = "GEMINI";
  private static final String LOCALAI_LABEL = "LocalAI";
  static final GeminiKeyStatusDto EMPTY_STATUS =
      new GeminiKeyStatusDto(false, "", null, false, "", "", PREF_AUTO);

  private AiProviderUiSupport() {}

  /**
   * Normalizes the configured AI provider preference into one of the canonical mode constants.
   *
   * <p>Used by dual-provider availability and model-label helpers so UI logic handles missing or
   * mixed-case preferences consistently. Returns {@code PREF_AUTO} when {@code status} or its
   * {@code aiProviderPreference()} is null or blank; otherwise trims and uppercases using {@link
   * Locale#ROOT}.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return normalized preference string (typically {@code AUTO}, {@code LOCALAI}, or {@code
   *     GEMINI})
   */
  static String normalizedPreference(GeminiKeyStatusDto status) {
    if (status == null
        || status.aiProviderPreference() == null
        || status.aiProviderPreference().isBlank()) {
      return PREF_AUTO;
    }
    return status.aiProviderPreference().trim().toUpperCase(Locale.ROOT);
  }

  /**
   * Determines whether at least one usable AI provider is available under the active preference.
   *
   * <p>Controls whether AI actions are enabled in the JSF interface. When {@code status} is null,
   * returns {@code false}; for {@code PREF_LOCALAI} requires {@code localAiFallbackEnabled()}; for
   * {@code PREF_GEMINI} requires {@code configured()}; and for {@code PREF_AUTO} (or any other
   * preference) returns {@code true} if either Gemini is configured or LocalAI fallback is enabled.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return {@code true} if the selected provider mode can serve AI requests
   */
  static boolean isDualProviderAvailable(GeminiKeyStatusDto status) {
    if (status == null) {
      return false;
    }
    String pref = normalizedPreference(status);
    if (PREF_LOCALAI.equals(pref)) {
      return status.localAiFallbackEnabled();
    }
    if (PREF_GEMINI.equals(pref)) {
      return status.configured();
    }
    return status.configured() || status.localAiFallbackEnabled();
  }

  /**
   * Checks whether AI requests will currently route to the LocalAI fallback backend.
   *
   * <p>Used to select UI model labels and provider badges. Returns {@code true} only when {@code
   * status} is non-null with {@code localAiFallbackEnabled()} true, and the normalized preference
   * is either {@code PREF_LOCALAI} or {@code PREF_AUTO} with no Gemini key configured.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return {@code true} when LocalAI will be used instead of Gemini
   */
  static boolean isUsingLocalAi(GeminiKeyStatusDto status) {
    if (status == null || !status.localAiFallbackEnabled()) {
      return false;
    }
    String pref = normalizedPreference(status);
    return PREF_LOCALAI.equals(pref) || (PREF_AUTO.equals(pref) && !status.configured());
  }

  /**
   * Determines whether an AI request with an optional per-section override will route to LocalAI.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @param providerOverride optional override ({@code GEMINI}, {@code LOCALAI}, or {@code AUTO})
   * @return {@code true} when LocalAI will be selected
   */
  static boolean isUsingLocalAi(GeminiKeyStatusDto status, String providerOverride) {
    if (providerOverride != null && !providerOverride.isBlank()) {
      String normalized = toAsciiUpper(providerOverride);
      if (PREF_LOCALAI.equals(normalized)) {
        return status != null && status.localAiFallbackEnabled();
      }
      if (PREF_GEMINI.equals(normalized)) {
        return false;
      }
    }
    return isUsingLocalAi(status);
  }

  static String toAsciiUpper(String raw) {
    if (raw == null) {
      return "";
    }
    String trimmed = raw.trim();
    StringBuilder out = new StringBuilder(trimmed.length());
    for (int i = 0; i < trimmed.length(); i++) {
      char ch = trimmed.charAt(i);
      out.append(ch >= 'a' && ch <= 'z' ? (char) (ch - 32) : ch);
    }
    return out.toString();
  }

  /**
   * Reports whether the user can override the default AI provider on individual AI sections.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return {@code true} when both a Gemini API key is configured and LocalAI fallback is enabled
   */
  static boolean canOverrideProvider(GeminiKeyStatusDto status) {
    return status != null && status.configured() && status.localAiFallbackEnabled();
  }

  /**
   * Builds the dropdown options for overriding the AI provider on an individual AI section.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return ordered list containing {@code Default (...)}, {@code Gemini}, and {@code LocalAI}
   */
  static List<ProviderOverrideOption> providerOverrideOptions(GeminiKeyStatusDto status) {
    String defaultProvider = isUsingLocalAi(status) ? LOCALAI_LABEL : "Gemini";
    return List.of(
        new ProviderOverrideOption("", "Default (" + defaultProvider + ")"),
        new ProviderOverrideOption(PREF_GEMINI, "Gemini"),
        new ProviderOverrideOption(PREF_LOCALAI, LOCALAI_LABEL));
  }

  public record ProviderOverrideOption(String value, String label) {}

  /**
   * Returns the display label of the active text-generation model for the current AI provider.
   *
   * <p>Shown in AI guidance cards to tell the user which model handles text prompts. When {@link
   * #isUsingLocalAi(GeminiKeyStatusDto)} is true, returns {@code status.localAiTextModel()} (or
   * {@code "LocalAI"} if null/blank); otherwise returns {@code "gemini-helium"}.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return human-readable text model identifier
   */
  static String activeTextModelLabel(GeminiKeyStatusDto status) {
    if (isUsingLocalAi(status)) {
      String model = status.localAiTextModel();
      return model == null || model.isBlank() ? LOCALAI_LABEL : model;
    }
    return "gemini-helium";
  }

  /**
   * Returns the display label of the active image-generation model for the current AI provider.
   *
   * <p>Shown in AI concept-render cards to tell the user which model generates visuals. When {@link
   * #isUsingLocalAi(GeminiKeyStatusDto)} is true, returns {@code status.localAiModel()} (or {@code
   * "LocalAI"} if null/blank); otherwise returns {@code "gemini-nano-banana-2.1"}.
   *
   * @param status provider status snapshot from the planner service, or {@code null}
   * @return human-readable image model identifier
   */
  static String activeImageModelLabel(GeminiKeyStatusDto status) {
    if (isUsingLocalAi(status)) {
      String model = status.localAiModel();
      return model == null || model.isBlank() ? LOCALAI_LABEL : model;
    }
    return "gemini-nano-banana-2.1";
  }
}
