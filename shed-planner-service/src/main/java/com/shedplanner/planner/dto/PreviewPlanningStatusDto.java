package com.shedplanner.planner.dto;

public record PreviewPlanningStatusDto(
    boolean enabled, String level, String status, String headline) {}
