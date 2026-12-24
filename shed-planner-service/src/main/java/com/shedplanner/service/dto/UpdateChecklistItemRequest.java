package com.shedplanner.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateChecklistItemRequest(
    @NotBlank(message = "Checklist item key is required")
        @Size(max = 80, message = "Checklist item key must be at most 80 characters")
        @Pattern(
            regexp = "^[a-z0-9_]+$",
            message = "Checklist item key must be lowercase alphanumeric with underscores")
        String itemKey,
    boolean completed) {}
