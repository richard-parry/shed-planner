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

  public String effectiveCommonAuthBaseUrl() {
    return (commonAuthBaseUrl == null || commonAuthBaseUrl.isBlank())
        ? authBaseUrl
        : commonAuthBaseUrl;
  }

  public int effectivePlannerReadTimeoutSeconds() {
    return plannerReadTimeoutSeconds > 0
        ? plannerReadTimeoutSeconds
        : DEFAULT_PLANNER_READ_TIMEOUT_SECONDS;
  }
}
