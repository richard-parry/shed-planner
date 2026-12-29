package com.shedplanner.planner.dto;

import java.util.Locale;

/** Normalizes optional per-request AI provider overrides across planner request DTOs. */
final class AiProviderOverrideNormalizer {

  static final String PATTERN = "^(|AUTO|GEMINI|LOCALAI)$";
  static final String MESSAGE = "AI provider override must be GEMINI, LOCALAI, or AUTO";

  private AiProviderOverrideNormalizer() {}

  static String normalize(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return raw.trim().toUpperCase(Locale.ROOT);
  }
}
