package com.shedplanner.planner.dto;

import java.math.BigDecimal;

public record MaterialItemDto(
    String name,
    BigDecimal quantity,
    String unit,
    BigDecimal estimatedCost,
    String suggestedSupplier,
    String category) {}
