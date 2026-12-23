package com.shedplanner.jsf.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.services")
public record ServiceClientProperties(String authBaseUrl, String plannerBaseUrl) {}
