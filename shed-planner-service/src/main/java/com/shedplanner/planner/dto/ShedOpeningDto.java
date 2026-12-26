package com.shedplanner.planner.dto;

/** Serialized opening geometry for the Three.js 3D viewport. */
public record ShedOpeningDto(
    String id,
    String kind,
    String wall,
    int offsetFromLeftMm,
    int widthMm,
    int heightMm,
    int sillHeightMm,
    String style) {}
