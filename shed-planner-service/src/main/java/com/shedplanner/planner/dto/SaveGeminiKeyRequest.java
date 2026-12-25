package com.shedplanner.planner.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveGeminiKeyRequest(
    @NotBlank(message = "Gemini API key is required")
        @Size(min = 10, max = 256, message = "Gemini API key must be between 10 and 256 characters")
        String apiKey) {}
