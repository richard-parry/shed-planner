package com.shedplanner.planner.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateProjectRequest(
    @NotBlank(message = "Project name is required")
        @Size(max = 120, message = "Project name must be at most 120 characters")
        String name,
    @NotBlank(message = "Project description is required")
        @Size(max = 1000, message = "Project description must be at most 1000 characters")
        String description,
    List<@Valid ProjectParameterDto> parameters) {

  public CreateProjectRequest {
    parameters = parameters == null ? List.of() : List.copyOf(parameters);
  }
}
