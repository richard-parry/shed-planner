package com.shedplanner.service.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record CatalogMaterialDto(
    UUID id,
    String materialKey,
    String displayName,
    String category,
    String unit,
    BigDecimal unitCost,
    UUID supplierId,
    String supplierName) {}
