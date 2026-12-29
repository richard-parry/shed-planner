package com.shedplanner.planner.dto;

public record DesignAuditFindingDto(
    String category,
    String severity,
    String title,
    String rationale,
    String suggestedChange,
    String expectedImpact) {}
