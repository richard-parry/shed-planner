package com.shedplanner.planner.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record GenerateVisualRequest(
    @Size(max = 250, message = "Garden setting note must be at most 250 characters")
        String settingNote,
    @Pattern(
            regexp = "^(|16:9|4:3|3:2|1:1)$",
            message = "Aspect ratio must be one of 16:9, 4:3, 3:2, or 1:1")
        String aspectRatio) {}
