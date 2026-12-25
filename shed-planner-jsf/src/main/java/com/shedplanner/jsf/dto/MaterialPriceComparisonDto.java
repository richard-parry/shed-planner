package com.shedplanner.jsf.dto;

import java.math.BigDecimal;

public record MaterialPriceComparisonDto(
    String materialName,
    BigDecimal quantity,
    String unit,
    BigDecimal staticEstimatedCost,
    String staticSupplier,
    BigDecimal liveUnitPrice,
    BigDecimal liveTotalCost,
    BigDecimal differenceGbp,
    String liveSupplier,
    String sourceUrl,
    String notes) {}
