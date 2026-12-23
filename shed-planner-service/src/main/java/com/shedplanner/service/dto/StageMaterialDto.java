package com.shedplanner.service.dto;

import java.math.BigDecimal;

public record StageMaterialDto(String name, BigDecimal quantity, String unit) {}
