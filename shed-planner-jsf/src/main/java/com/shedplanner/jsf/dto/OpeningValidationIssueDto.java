package com.shedplanner.jsf.dto;

/** Validation issue reported for a manually positioned door or window opening. */
public record OpeningValidationIssueDto(String openingId, String code, String message) {}
