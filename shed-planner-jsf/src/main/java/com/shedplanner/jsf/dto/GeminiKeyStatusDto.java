package com.shedplanner.jsf.dto;

import java.time.Instant;

public record GeminiKeyStatusDto(
    boolean configured,
    String maskedKey,
    Instant updatedAt,
    boolean localAiFallbackEnabled,
    String localAiModel,
    String localAiTextModel,
    String aiProviderPreference) {}
