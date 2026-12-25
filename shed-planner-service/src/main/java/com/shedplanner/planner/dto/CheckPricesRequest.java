package com.shedplanner.planner.dto;

import jakarta.validation.constraints.Size;

public record CheckPricesRequest(
    @Size(max = 100, message = "Region must be at most 100 characters") String region) {}
