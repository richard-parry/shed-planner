package com.shedplanner.service.dto;

public record CutListItemDto(
    String stage,
    String component,
    String material,
    int quantity,
    String cutDimensions,
    String stockSource,
    String notes) {}
