package com.shedplanner.jsf.dto;

import java.math.BigDecimal;

public record MaterialItemDto(
    String name,
    BigDecimal quantity,
    String unit,
    BigDecimal estimatedCost,
    String suggestedSupplier,
    String category) {}
