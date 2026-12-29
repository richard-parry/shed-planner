package com.shedplanner.jsf.dto;

public record DesignAuditFindingDto(
    String category,
    String severity,
    String title,
    String rationale,
    String suggestedChange,
    String expectedImpact) {}
