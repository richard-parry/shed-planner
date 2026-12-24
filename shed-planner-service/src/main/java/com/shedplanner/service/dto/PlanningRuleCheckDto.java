package com.shedplanner.service.dto;

public record PlanningRuleCheckDto(
    String ruleName, String status, String requirement, String assessment) {}
