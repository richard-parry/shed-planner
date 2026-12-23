package com.shedplanner.jsf.dto;

import java.math.BigDecimal;

public record StageMaterialDto(String name, BigDecimal quantity, String unit) {}
