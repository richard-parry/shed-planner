package com.shedplanner.planner.dto;

import jakarta.validation.Valid;
import java.util.List;

public record ProjectPreviewRequest(List<@Valid ProjectParameterDto> parameters) {

  public ProjectPreviewRequest {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }
}
