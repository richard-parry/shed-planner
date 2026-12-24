package com.shedplanner.jsf.dto;

public record ChecklistItemDto(
    String itemKey,
    String category,
    String title,
    String detail,
    boolean essential,
    boolean completed) {}
