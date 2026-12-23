package com.shedplanner.jsf.dto;

import java.util.List;

public record CreateProjectRequest(
    String name, String description, List<ProjectParameterDto> parameters) {

  public CreateProjectRequest {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }
}
