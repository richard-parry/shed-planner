package com.shedplanner.service.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectVisualDto(
    UUID projectId,
    String mimeType,
    String imageBase64,
    String settingNote,
    String aspectRatio,
    String modelName,
    Instant generatedAt) {}
