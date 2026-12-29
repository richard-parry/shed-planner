package com.shedplanner.planner.dto;

import java.util.List;

public record BuildScheduleSessionDto(
    int weekendNumber,
    String dayLabel,
    String focusTitle,
    int estimatedHours,
    List<String> tasks,
    boolean weatherSensitive,
    String weatherNote,
    boolean twoPersonLiftRequired,
    String safetyAndSkillNote) {

  public BuildScheduleSessionDto {
    tasks = tasks == null ? List.of() : List.copyOf(tasks);
  }
}
