package com.shedplanner.jsf.dto;

import java.util.UUID;

public record SupplierDto(UUID id, String name, String category, String website, String notes) {}
