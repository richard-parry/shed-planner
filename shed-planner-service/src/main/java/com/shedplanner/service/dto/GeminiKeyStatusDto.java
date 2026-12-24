package com.shedplanner.service.dto;

import java.time.Instant;

public record GeminiKeyStatusDto(
    boolean configured,
    String maskedKey,
    Instant updatedAt,
    boolean localAiFallbackEnabled,
    String localAiModel) {}
