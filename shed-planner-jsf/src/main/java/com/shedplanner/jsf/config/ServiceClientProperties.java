package com.shedplanner.jsf.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "shed.services")
public record ServiceClientProperties(
    String authBaseUrl,
    String commonAuthBaseUrl,
    boolean commonAuthEnabled,
    boolean authFallbackEnabled,
    String plannerBaseUrl,
    int plannerReadTimeoutSeconds) {

  private static final int DEFAULT_PLANNER_READ_TIMEOUT_SECONDS = 300;

  @ConstructorBinding
  public ServiceClientProperties {}

  public ServiceClientProperties(String authBaseUrl, String plannerBaseUrl) {
    this(authBaseUrl, "", false, true, plannerBaseUrl, DEFAULT_PLANNER_READ_TIMEOUT_SECONDS);
  }

  public ServiceClientProperties(
      String authBaseUrl, String plannerBaseUrl, int plannerReadTimeoutSeconds) {
    this(authBaseUrl, "", false, true, plannerBaseUrl, plannerReadTimeoutSeconds);
  }

  /**
   * Resolves the effective base URL for the common authentication service.
   *
   * <p>Falls back to {@code authBaseUrl} when {@code commonAuthBaseUrl} is {@code null} or blank;
   * otherwise returns {@code commonAuthBaseUrl}.
   *
   * @return non-blank base URL to use for common authentication requests
   */
  public String effectiveCommonAuthBaseUrl() {
    return (commonAuthBaseUrl == null || commonAuthBaseUrl.isBlank())
        ? authBaseUrl
        : commonAuthBaseUrl;
  }

  /**
   * Resolves the effective read timeout in seconds for planner service HTTP calls.
   *
   * <p>Returns {@code plannerReadTimeoutSeconds} if it is strictly greater than zero; otherwise
   * falls back to 300 seconds.
   *
   * @return positive planner read timeout in seconds
   */
  public int effectivePlannerReadTimeoutSeconds() {
    return plannerReadTimeoutSeconds > 0
        ? plannerReadTimeoutSeconds
        : DEFAULT_PLANNER_READ_TIMEOUT_SECONDS;
  }
}
