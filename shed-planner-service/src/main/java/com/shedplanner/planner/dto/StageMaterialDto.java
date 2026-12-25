package com.shedplanner.planner.dto;

import java.math.BigDecimal;

public record StageMaterialDto(String name, BigDecimal quantity, String unit) {}
