package com.shedplanner.jsf.dto;

import java.math.BigDecimal;
import java.util.UUID;

public record SaveCatalogMaterialRequest(
    String materialKey,
    String displayName,
    String category,
    String unit,
    BigDecimal unitCost,
    UUID supplierId) {}
