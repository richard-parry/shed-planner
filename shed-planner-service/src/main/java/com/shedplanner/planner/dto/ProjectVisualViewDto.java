package com.shedplanner.planner.dto;

public record ProjectVisualViewDto(
    String viewKey, String label, String category, String mimeType, String imageBase64) {}
