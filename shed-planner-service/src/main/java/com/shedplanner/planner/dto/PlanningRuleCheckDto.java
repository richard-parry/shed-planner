package com.shedplanner.planner.dto;

public record PlanningRuleCheckDto(
    String ruleName, String status, String requirement, String assessment) {}
