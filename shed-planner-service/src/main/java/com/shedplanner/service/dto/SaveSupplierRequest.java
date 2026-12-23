package com.shedplanner.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SaveSupplierRequest(
    @NotBlank(message = "Supplier name is required")
        @Size(max = 150, message = "Supplier name must be at most 150 characters")
        String name,
    @NotBlank(message = "Category is required")
        @Size(max = 40, message = "Category must be at most 40 characters")
        String category,
    @Size(max = 255, message = "Website must be at most 255 characters") String website,
    @Size(max = 500, message = "Notes must be at most 500 characters") String notes) {}
