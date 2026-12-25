package com.shedplanner.planner.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.auth")
public record AuthServiceProperties(String baseUrl) {}
