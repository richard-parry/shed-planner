package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.gemini")
public record GeminiProperties(
    String baseUrl,
    String model,
    String apiRevision,
    String encryptionSecret,
    int connectTimeoutSeconds,
    int readTimeoutSeconds) {}
