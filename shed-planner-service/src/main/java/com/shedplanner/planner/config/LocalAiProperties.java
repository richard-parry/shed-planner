package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.localai")
public record LocalAiProperties(
    boolean enabled,
    String baseUrl,
    String model,
    String apiKey,
    int connectTimeoutSeconds,
    int readTimeoutSeconds) {}
