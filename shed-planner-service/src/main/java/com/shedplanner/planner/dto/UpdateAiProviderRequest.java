package com.shedplanner.planner.dto;

import jakarta.validation.constraints.NotBlank;

public record UpdateAiProviderRequest(
    @NotBlank(message = "AI provider preference is required") String aiProviderPreference) {}
