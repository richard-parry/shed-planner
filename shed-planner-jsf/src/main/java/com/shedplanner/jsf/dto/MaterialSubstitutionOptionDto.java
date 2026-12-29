package com.shedplanner.jsf.dto;

import java.math.BigDecimal;

public record MaterialSubstitutionOptionDto(
    String currentMaterial,
    String suggestedCatalogMaterial,
    String suggestedSupplier,
    String focusTag,
    BigDecimal estimatedCostDeltaGbp,
    String pros,
    String cons,
    String suitabilityNote) {}
