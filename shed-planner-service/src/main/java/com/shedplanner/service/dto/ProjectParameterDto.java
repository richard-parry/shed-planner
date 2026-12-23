package com.shedplanner.service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProjectParameterDto(
    @NotBlank(message = "Parameter key is required") @Size(max = 80) String key,
    @NotBlank(message = "Parameter value is required") @Size(max = 200) String value,
    @Size(max = 40) String unit) {}
