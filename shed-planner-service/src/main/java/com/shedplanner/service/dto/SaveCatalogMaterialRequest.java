package com.shedplanner.service.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record SaveCatalogMaterialRequest(
    @NotBlank(message = "Material key is required")
        @Size(max = 80, message = "Material key must be at most 80 characters")
        String materialKey,
    @NotBlank(message = "Display name is required")
        @Size(max = 150, message = "Display name must be at most 150 characters")
        String displayName,
    @NotBlank(message = "Category is required")
        @Size(max = 40, message = "Category must be at most 40 characters")
        String category,
    @NotBlank(message = "Unit is required")
        @Size(max = 40, message = "Unit must be at most 40 characters")
        String unit,
    @NotNull(message = "Unit cost is required")
        @DecimalMin(value = "0.00", message = "Unit cost cannot be negative")
        BigDecimal unitCost,
    @NotNull(message = "Supplier is required") UUID supplierId) {}
