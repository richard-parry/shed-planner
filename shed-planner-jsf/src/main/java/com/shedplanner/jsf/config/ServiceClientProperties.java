package com.shedplanner.jsf.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@ConfigurationProperties(prefix = "shed.services")
public record ServiceClientProperties(
    String authBaseUrl, String plannerBaseUrl, int plannerReadTimeoutSeconds) {

  private static final int DEFAULT_PLANNER_READ_TIMEOUT_SECONDS = 300;

  @ConstructorBinding
  public ServiceClientProperties {}

  public ServiceClientProperties(String authBaseUrl, String plannerBaseUrl) {
    this(authBaseUrl, plannerBaseUrl, DEFAULT_PLANNER_READ_TIMEOUT_SECONDS);
  }

  public int effectivePlannerReadTimeoutSeconds() {
    return plannerReadTimeoutSeconds > 0
        ? plannerReadTimeoutSeconds
        : DEFAULT_PLANNER_READ_TIMEOUT_SECONDS;
  }
}
