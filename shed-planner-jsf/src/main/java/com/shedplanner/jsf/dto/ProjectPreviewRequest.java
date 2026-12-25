package com.shedplanner.jsf.dto;

import java.util.List;

public record ProjectPreviewRequest(List<ProjectParameterDto> parameters) {

  public ProjectPreviewRequest {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }
}
