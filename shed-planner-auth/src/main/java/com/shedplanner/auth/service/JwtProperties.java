package com.shedplanner.auth.service;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "shed.jwt")
public record JwtProperties(String secret, long expirationMs) {}
