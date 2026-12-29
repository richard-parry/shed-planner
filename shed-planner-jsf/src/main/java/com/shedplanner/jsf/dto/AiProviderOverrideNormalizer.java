package com.shedplanner.jsf.dto;

import java.util.Locale;

/** Normalizes optional per-request AI provider overrides across JSF request DTOs. */
final class AiProviderOverrideNormalizer {

  private AiProviderOverrideNormalizer() {}

  static String normalize(String raw) {
    if (raw == null || raw.isBlank()) {
      return null;
    }
    return raw.trim().toUpperCase(Locale.ROOT);
  }
}
