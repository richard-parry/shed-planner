package com.shedplanner.jsf.dto;

public record StructuralCheckDto(
    String member,
    String sectionSize,
    int spacingMm,
    double spanMeters,
    double maxAllowableSpanMeters,
    int utilizationPercent,
    String status,
    String notes) {}
