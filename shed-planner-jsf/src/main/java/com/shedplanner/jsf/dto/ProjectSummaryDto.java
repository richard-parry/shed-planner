package com.shedplanner.jsf.dto;

import java.time.Instant;
import java.util.UUID;

public record ProjectSummaryDto(
    UUID id,
    String name,
    String description,
    Instant createdAt,
    String frontViewSvg,
    String sideViewSvg) {}
