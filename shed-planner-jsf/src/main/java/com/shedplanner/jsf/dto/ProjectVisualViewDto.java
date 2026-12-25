package com.shedplanner.jsf.dto;

public record ProjectVisualViewDto(
    String viewKey, String label, String category, String mimeType, String imageBase64) {}
