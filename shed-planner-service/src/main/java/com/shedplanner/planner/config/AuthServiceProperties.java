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

  public String effectiveCommonBaseUrl() {
    return (commonBaseUrl == null || commonBaseUrl.isBlank()) ? baseUrl : commonBaseUrl;
  }
}
