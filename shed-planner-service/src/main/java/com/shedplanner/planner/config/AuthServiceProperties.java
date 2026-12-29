package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "shed.auth")
public record AuthServiceProperties(
    String baseUrl, String commonBaseUrl, boolean commonEnabled, boolean fallbackEnabled) {

  @ConstructorBinding
  public AuthServiceProperties {}

  public AuthServiceProperties(String baseUrl) {
    this(baseUrl, "", false, true);
  }

  /**
   * Resolves the base URL to use when calling the shared common authentication service.
   *
   * <p>Returns {@code commonBaseUrl} when it is non-null and contains non-whitespace characters;
   * otherwise falls back to the primary {@code baseUrl} so callers always receive a usable target
   * URL without duplicating blank-check logic.
   *
   * @return the configured {@code commonBaseUrl} if non-blank, or {@code baseUrl} as a fallback
   */
  public String effectiveCommonBaseUrl() {
    return (commonBaseUrl == null || commonBaseUrl.isBlank()) ? baseUrl : commonBaseUrl;
  }
}
