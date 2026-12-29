package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.localai")
public record LocalAiProperties(
    boolean enabled,
    String baseUrl,
    String model,
    String textModel,
    String apiKey,
    int connectTimeoutSeconds,
    int readTimeoutSeconds) {

  public static final String DEFAULT_TEXT_MODEL = "gemma-3-4b-it";

  public LocalAiProperties {
    if (textModel == null || textModel.isBlank()) {
      textModel = DEFAULT_TEXT_MODEL;
    }
  }
}
