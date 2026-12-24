package com.shedplanner.service.dto;

import java.util.List;

public record DiyChecklistDto(
    List<ChecklistItemDto> toolsAndPpe,
    List<ChecklistItemDto> baseGotchas,
    List<ChecklistItemDto> roofGotchas,
    List<ChecklistItemDto> costTips) {

  public DiyChecklistDto {
    toolsAndPpe = toolsAndPpe == null ? List.of() : List.copyOf(toolsAndPpe);
    baseGotchas = baseGotchas == null ? List.of() : List.copyOf(baseGotchas);
    roofGotchas = roofGotchas == null ? List.of() : List.copyOf(roofGotchas);
    costTips = costTips == null ? List.of() : List.copyOf(costTips);
  }
}
