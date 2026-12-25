package com.shedplanner.planner.dto;

public record ChecklistItemDto(
    String itemKey,
    String category,
    String title,
    String detail,
    boolean essential,
    boolean completed) {}
