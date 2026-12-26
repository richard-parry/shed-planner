package com.shedplanner.planner.dto;

/** Validation issue reported for a manually positioned door or window opening. */
public record OpeningValidationIssueDto(String openingId, String code, String message) {}
